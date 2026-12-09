package com.brunonegro.auth_service.controller;

import com.brunonegro.auth_service.dto.AuthenticationRequest;
import com.brunonegro.auth_service.dto.AuthenticationResponseDTO;
import com.brunonegro.auth_service.service.UserDetailsServiceImp;
import com.brunonegro.auth_service.utils.JwtUtils;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
public class AuthenticationController {

    @Autowired
    private UserDetailsServiceImp userDetailService;

    // false only to serve over plain HTTP on a host other than localhost
    @Value("${COOKIE_SECURE:true}")
    private boolean cookieSecure;

    @PostMapping("/auth/login")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public AuthenticationResponseDTO login(@RequestBody AuthenticationRequest authenticationRequest,
                                           HttpServletResponse response) {
        AuthenticationResponseDTO login = userDetailService.login(authenticationRequest);
        setTokenCookie(response, login.getToken(), Duration.ofMillis(JwtUtils.DURACION_TOKEN_MS));
        return login;
    }

    // The browser cannot delete an HttpOnly cookie. DELETE, so another site cannot trigger it with a form
    @DeleteMapping("/auth/logout")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        setTokenCookie(response, "", Duration.ZERO);
    }

    // api-gateway turns this cookie into the Authorization header
    private void setTokenCookie(HttpServletResponse response, String token, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("bn_admin_token", token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString());
    }
}
