package com.brunonegro.auth_service.service;

import com.brunonegro.auth_service.dto.AuthenticationRequest;
import com.brunonegro.auth_service.dto.AuthenticationResponseDTO;
import com.brunonegro.auth_service.model.UserSec;
import com.brunonegro.auth_service.repository.IUserSecRepository;
import com.brunonegro.auth_service.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class UserDetailsServiceImp implements UserDetailsService {

    @Autowired
    private IUserSecRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtils jwtUtils;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserSec userSec = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User " + username + " not found"));

        List<SimpleGrantedAuthority> authorities = new ArrayList<>();

        // Roles -> "ROLE_" prefix so hasRole("X") works
        userSec.getRolesList().forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getRole())));

        // Permissions -> plain authorities (hasAuthority("X"))
        userSec.getRolesList().stream()
                .flatMap(role -> role.getPermissionsList().stream())
                .forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission.getPermissionName())));

        return new User(
                userSec.getUsername(),
                userSec.getPassword(),
                userSec.isEnabled(),
                userSec.isAccountNotExpired(),
                userSec.isCredentialNotExpired(),
                userSec.isAccountNotLocked(),
                authorities);
    }

    public AuthenticationResponseDTO login(AuthenticationRequest authenticationRequest) {
        String username = authenticationRequest.getUsername();
        String password = authenticationRequest.getPassword();

        Authentication authentication = this.authentication(username, password);

        String token = jwtUtils.tokenCreation(authentication);
        return AuthenticationResponseDTO.builder()
                .username(username)
                .msg("Login Successful")
                .token(token)
                .build();
    }

    private Authentication authentication(String username, String password) {
        UserDetails user = loadUserByUsername(username);

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException("Incorrect username or password");
        }

        // Checks the 4 account status flags (enabled, locked, expired, credentials expired)
        new AccountStatusUserDetailsChecker().check(user);

        return new UsernamePasswordAuthenticationToken(user, password, user.getAuthorities());
    }

}
