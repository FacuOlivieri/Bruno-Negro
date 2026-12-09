package com.brunonegro.eureka_server.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // Eureka clients cannot send a CSRF token
                .csrf(csrf -> csrf.ignoringRequestMatchers("/eureka/**"))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    @Bean
    public UserDetailsService userDetailsService(@Value("${security.basic.user}") String user,
                                                 @Value("${security.basic.password}") String password) {
        // Clients send it inside the defaultZone URL: characters such as ':' or '@' would silently break their login
        if (!password.matches("[A-Za-z0-9._~-]+")) {
            throw new IllegalStateException("EUREKA_PASSWORD only allows letters, digits and . _ ~ - (openssl rand -hex 32)");
        }
        return new InMemoryUserDetailsManager(User.withUsername(user).password("{noop}" + password).build());
    }

}
