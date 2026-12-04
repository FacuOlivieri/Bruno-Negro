package com.brunonegro.client_service.config;

import com.brunonegro.client_service.config.filter.JwtTokenValidator;
import com.brunonegro.client_service.utils.JwtUtils;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtUtils jwtUtils;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // Safe to disable: auth is a Bearer token in a header, there are no session cookies
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // The internal /error dispatch skips the JWT filter; without this a 403 or 404 would turn into a 401
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Public: sign up and login
                        .requestMatchers(HttpMethod.POST, "/api/clients/create", "/api/clients/loginRequest").permitAll()
                        // Public: used by other services (cart validates the client, sale reads the client data).
                        // The id must be numeric, otherwise {id} would also match "all" and "email", which are admin only
                        .requestMatchers(HttpMethod.GET, "/api/clients/find/{id:\\d+}", "/api/clients/find/{id:\\d+}/for-sale").permitAll()
                        // Everything else (list all, search by email, update, delete) is admin only; hasRole("ADMIN") checks "ROLE_ADMIN"
                        .anyRequest().hasRole("ADMIN"))
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(new JwtTokenValidator(jwtUtils), BasicAuthenticationFilter.class)
                .build();
    }

}
