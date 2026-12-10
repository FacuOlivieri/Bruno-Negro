package com.brunonegro.client_service.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.Claim;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.auth0.jwt.interfaces.JWTVerifier;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class JwtUtils {

    // Token lifetime: 2 hours
    public static final long DURACION_TOKEN_MS = 2 * 60 * 60000;

    // Guest token lifetime: 7 days, so the guest's cart survives between visits
    public static final long DURACION_TOKEN_INVITADO_MS = 7 * 24 * 60 * 60 * 1000L;

    private static final int MIN_KEY_LENGTH = 32;

    @Value("${security.jwt.user.generator}")
    private String userGenerator;

    @Value("${security.jwt.private.key}")
    private String privateKey;

    // Two services sign tokens with this key and the app is reachable from the internet: a short key can be brute-forced
    @PostConstruct
    void validatePrivateKey() {
        if (privateKey == null || privateKey.length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException("PRIVATE_SEC_KEY must be at least " + MIN_KEY_LENGTH
                    + " characters, or the tokens it signs can be forged (generate one with: openssl rand -hex 32)");
        }
    }

    public String tokenCreation(Authentication authentication) {

        Algorithm algorithm = Algorithm.HMAC256(privateKey);
        String username = authentication.getName();
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + DURACION_TOKEN_MS);

        String authorities = authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        return JWT.create()
                .withIssuer(this.userGenerator)
                .withSubject(username)
                .withClaim("authorities", authorities)
                .withIssuedAt(ahora)
                .withExpiresAt(expiracion)
                .withJWTId(UUID.randomUUID().toString())
                .withNotBefore(ahora)
                .sign(algorithm);
    }

    // A guest has no account: the subject is "guest-{uuid}", so it never matches a "client-{id}" rule
    public String guestTokenCreation() {

        Algorithm algorithm = Algorithm.HMAC256(privateKey);
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + DURACION_TOKEN_INVITADO_MS);

        return JWT.create()
                .withIssuer(this.userGenerator)
                .withSubject("guest-" + UUID.randomUUID())
                .withClaim("authorities", "ROLE_GUEST")
                .withIssuedAt(ahora)
                .withExpiresAt(expiracion)
                .withJWTId(UUID.randomUUID().toString())
                .withNotBefore(ahora)
                .sign(algorithm);
    }

    public DecodedJWT verifyToken(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(privateKey);
            JWTVerifier verifier = this.armadoDeVerificadorDeTokens(algorithm);
            return verifier.verify(token);
        } catch (JWTVerificationException exception) {
            throw new JWTVerificationException("Invalid token. Not Authorized!!");
        }
    }

    public String extractUsername(DecodedJWT decodedJWT) {
        return decodedJWT.getSubject();
    }

    public Claim getSpecificClaim(DecodedJWT decodedJWT, String claimName) {
        return decodedJWT.getClaim(claimName);
    }

    public Map<String, Claim> returnAllClaims(DecodedJWT decodedJWT) {
        return decodedJWT.getClaims();
    }

    //////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

    private JWTVerifier armadoDeVerificadorDeTokens(Algorithm algorithm) {
        return JWT.require(algorithm)
                .withIssuer(this.userGenerator)
                .build();
    }

}
