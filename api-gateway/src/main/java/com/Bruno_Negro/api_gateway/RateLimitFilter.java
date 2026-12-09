package com.Bruno_Negro.api_gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// Brute force and spam stop here: login, sign-up, guest token, cart creation and purchase get a per-IP quota
// (IPv6 clients by their /64 prefix).
// shortcut: fixed window, in memory and per instance: valid for a single gateway; with several, move the counters to Redis.
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final String MESSAGE = "{\"message\":\"Demasiados intentos. Probá de nuevo en unos minutos.\"}";

    private static final long SWEEP_EVERY_NANOS = Duration.ofMinutes(1).toNanos();

    // Caddy is the only trusted proxy: the client is the last X-Forwarded-For entry. Without the header
    // (Vite in development) it falls back to the remote address.
    private static final XForwardedRemoteAddressResolver CLIENT_IP = XForwardedRemoteAddressResolver.maxTrustedIndex(1);

    private record Rule(String group, PathPattern path, int max, long windowNanos) {
    }

    // end is a System.nanoTime() value (monotonic): always compare it by difference, never with < or >
    private record Window(long end, int count) {
    }

    private final List<Rule> rules;
    private final int maxEntries;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong nextSweep = new AtomicLong(System.nanoTime() + SWEEP_EVERY_NANOS);
    private final AtomicLong lastFullLog = new AtomicLong(System.nanoTime() - SWEEP_EVERY_NANOS);

    public RateLimitFilter(
            @Value("${rate-limit.login.max:10}") int loginMax,
            @Value("${rate-limit.login.window:1m}") Duration loginWindow,
            @Value("${rate-limit.signup.max:5}") int signupMax,
            @Value("${rate-limit.signup.window:1h}") Duration signupWindow,
            @Value("${rate-limit.guest.max:10}") int guestMax,
            @Value("${rate-limit.guest.window:1m}") Duration guestWindow,
            @Value("${rate-limit.purchase.max:10}") int purchaseMax,
            @Value("${rate-limit.purchase.window:1m}") Duration purchaseWindow,
            @Value("${rate-limit.max-entries:50000}") int maxEntries) {
        if (maxEntries <= 0) {
            throw new IllegalStateException("rate-limit.max-entries must be greater than 0 (got " + maxEntries + ")");
        }
        this.maxEntries = maxEntries;
        // The login group covers both logins (admin and client): they share the quota of one IP.
        // The guest group also covers cart creation: a guest token could otherwise create unlimited carts.
        this.rules = List.of(
                rule("login", "/auth-service/auth/login", loginMax, loginWindow),
                rule("login", "/client-service/api/clients/loginRequest", loginMax, loginWindow),
                rule("signup", "/client-service/api/clients/create", signupMax, signupWindow),
                rule("guest", "/client-service/api/clients/guest", guestMax, guestWindow),
                rule("guest", "/cart-service/api/carts/create", guestMax, guestWindow),
                rule("purchase", "/sale-service/api/sales/create", purchaseMax, purchaseWindow));
    }

    private static Rule rule(String group, String path, int max, Duration window) {
        // Fail fast: a zero or negative value would block everything or never block
        if (max <= 0) {
            throw new IllegalStateException("rate-limit." + group + ".max must be greater than 0 (got " + max + ")");
        }
        // Spring reads a bare number (window: 60) as milliseconds, so a unit-less value would be a silent 60 ms window
        if (window.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalStateException("rate-limit." + group + ".window must be at least 1s (got " + window.toMillis()
                    + "ms): write it with a unit, like 30s, 1m or 1h (a number without unit means milliseconds)");
        }
        // Spring's own matcher, like CookieAuthFilter, so the path is read the way the services read it
        return new Rule(group, PathPatternParser.defaultInstance.parse(path), max, window.toNanos());
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!HttpMethod.POST.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }
        // Before the route's RewritePath (order 1): this is still the public /service/... path
        var path = exchange.getRequest().getPath().pathWithinApplication();
        Rule rule = rules.stream().filter(r -> r.path().matches(path)).findFirst().orElse(null);
        if (rule == null) {
            return chain.filter(exchange);
        }

        long now = System.nanoTime();
        sweep(now, false);
        String client = clientKey(exchange);
        String key = client + "|" + rule.group();
        if (!windows.containsKey(key) && windows.size() >= maxEntries) {
            sweep(now, true);
            // shortcut: when the map is still full of live windows, new clients get 429 (fail closed) so a flood of
            // spoofed or rotating addresses cannot exhaust the heap; it may overshoot the cap slightly under
            // concurrency. Raise rate-limit.max-entries, or move the counters to Redis, if real traffic reaches it.
            if (windows.size() >= maxEntries) {
                // At most one line per sweep interval: during a flood this branch runs on every request
                long last = lastFullLog.get();
                if (now - last >= SWEEP_EVERY_NANOS && lastFullLog.compareAndSet(last, now)) {
                    log.warn("Rate limit table full ({} entries): refusing new clients with 429", maxEntries);
                }
                return tooManyRequests(exchange, SWEEP_EVERY_NANOS / 1_000_000_000L);
            }
        }
        Window window = windows.compute(key, (k, current) ->
                current == null || now - current.end() >= 0
                        ? new Window(now + rule.windowNanos(), 1)
                        : new Window(current.end(), current.count() + 1));
        if (window.count() <= rule.max()) {
            return chain.filter(exchange);
        }
        // Only the first request over the limit in a window is logged, not every blocked one
        if (window.count() == rule.max() + 1) {
            log.warn("Rate limit exceeded: group={} client={}", rule.group(), mask(client));
        }
        return tooManyRequests(exchange, Math.max(1, (window.end() - now + 999_999_999L) / 1_000_000_000L));
    }

    private String clientKey(ServerWebExchange exchange) {
        InetSocketAddress address = CLIENT_IP.resolve(exchange);
        return address == null ? "unknown" : clientKey(address);
    }

    // IPv4 as is; IPv6 by its /64 prefix (one subscriber owns a whole /64, so full addresses would be free to rotate).
    // An IPv4-mapped IPv6 address (::ffff:1.2.3.4) counts as the IPv4 one.
    static String clientKey(InetSocketAddress address) {
        InetAddress ip = address.getAddress();
        String host = address.getHostString();
        if (ip == null && host.indexOf(':') >= 0) {
            try {
                ip = InetAddress.getByName(host); // an IPv6 literal: parsed, no DNS lookup
            } catch (UnknownHostException e) {
                // not an address: keyed by the raw text below
            }
        }
        if (ip == null) {
            return host;
        }
        byte[] b = ip.getAddress();
        if (b.length != 16) {
            return ip.getHostAddress();
        }
        boolean mapped = b[10] == (byte) 0xff && b[11] == (byte) 0xff;
        for (int i = 0; i < 10; i++) {
            mapped &= b[i] == 0;
        }
        if (mapped) {
            return (b[12] & 0xff) + "." + (b[13] & 0xff) + "." + (b[14] & 0xff) + "." + (b[15] & 0xff);
        }
        return String.format("%02x%02x:%02x%02x:%02x%02x:%02x%02x::/64", b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]);
    }

    // For the logs: an IPv6 key is already a prefix; an IPv4 one loses its last octet
    static String mask(String key) {
        int dot = key.lastIndexOf('.');
        return key.indexOf(':') < 0 && dot > 0 ? key.substring(0, dot) + ".x" : key;
    }

    // Drops the expired windows at most once a minute (or right now when forced), so the map does not grow
    // with every IP that ever came
    private void sweep(long now, boolean force) {
        long next = nextSweep.get();
        if (force) {
            nextSweep.set(now + SWEEP_EVERY_NANOS);
        } else if (now - next < 0 || !nextSweep.compareAndSet(next, now + SWEEP_EVERY_NANOS)) {
            return;
        }
        windows.values().removeIf(w -> now - w.end() >= 0);
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, long retryAfterSeconds) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(MESSAGE.getBytes(StandardCharsets.UTF_8))));
    }

    // Ahead of the route's RewritePath (order 1) and of CookieAuthFilter (100)
    @Override
    public int getOrder() {
        return 0;
    }
}
