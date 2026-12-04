package com.brunonegro.auth_service.controller;

import com.brunonegro.auth_service.dto.AuthenticationRequest;
import com.brunonegro.auth_service.dto.AuthenticationResponseDTO;
import com.brunonegro.auth_service.service.UserDetailsServiceImp;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthenticationController {

    @Autowired
    private UserDetailsServiceImp userDetailService;

    @PostMapping("/auth/login")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public AuthenticationResponseDTO login(@RequestBody AuthenticationRequest authenticationRequest) {
        return userDetailService.login(authenticationRequest);
    }
}
