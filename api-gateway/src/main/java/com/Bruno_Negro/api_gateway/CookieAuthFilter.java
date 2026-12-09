package com.Bruno_Negro.api_gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

// The front stores no token: login leaves it in an HttpOnly cookie and this filter turns it into the Bearer
// header the services already read. Only where it is needed: an expired token gets a 401 even on public routes
@Component
public class CookieAuthFilter implements GlobalFilter, Ordered {

    // CSRF: another origin cannot add this header without a CORS preflight, and no CORS is configured
    private static final String CSRF_HEADER = "X-Requested-With";
    // Same names as the cookies set by auth-service and client-service
    private static final String ADMIN_COOKIE = "bn_admin_token";
    private static final String CLIENT_COOKIE = "bn_client_token";

    private static final Set<HttpMethod> WRITES =
            Set.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);
    // Spring's own matcher, so the paths are read the way the services read them
    private static final List<PathPattern> OWN_ACCOUNT = Stream
            .of("/api/clients/find/{id:[0-9]+}", "/api/clients/update/{id:[0-9]+}")
            .map(PathPatternParser.defaultInstance::parse)
            .toList();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String cookieName = cookieFor(exchange);
        HttpCookie cookie = cookieName == null ? null : request.getCookies().getFirst(cookieName);

        // An explicit Authorization header wins
        if (cookie == null
                || request.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)
                || !request.getHeaders().containsHeader(CSRF_HEADER)) {
            return chain.filter(exchange);
        }
        return chain.filter(exchange.mutate()
                .request(builder -> builder.headers(headers -> headers.setBearerAuth(cookie.getValue())))
                .build());
    }

    // The service comes from the matched route, not from parsing the incoming path
    private String cookieFor(ServerWebExchange exchange) {
        Route route = exchange.getRequiredAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String service = String.valueOf(route.getUri().getHost()).toLowerCase(Locale.ROOT);
        PathContainer path = exchange.getRequest().getPath().pathWithinApplication();

        return switch (service) {
            case "product-service" -> WRITES.contains(exchange.getRequest().getMethod()) ? ADMIN_COOKIE : null;
            case "client-service" -> OWN_ACCOUNT.stream().anyMatch(p -> p.matches(path)) ? CLIENT_COOKIE : null;
            case "cart-service", "sale-service" -> CLIENT_COOKIE;
            default -> null;
        };
    }

    // After the route's RewritePath (order 1): the path seen here is the one the service receives
    @Override
    public int getOrder() {
        return 100;
    }
}
