package com.brunonegro.client_service.controller;

import com.brunonegro.client_service.dto.ClientRequestDTO;
import com.brunonegro.client_service.dto.ClientDTO;
import com.brunonegro.client_service.dto.ClientForSaleResponseDTO;
import com.brunonegro.client_service.dto.LoginDTO;
import com.brunonegro.client_service.dto.LoginResponseDTO;
import com.brunonegro.client_service.service.ClientService;
import com.brunonegro.client_service.utils.JwtUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    @Autowired
    private ClientService clientService;

    @Autowired
    private JwtUtils jwtUtils;

    // false only to serve over plain HTTP on a host other than localhost
    @Value("${COOKIE_SECURE:true}")
    private boolean cookieSecure;


    /////////////////////// Get ///////////////////////


    @GetMapping("/find/all")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public List<ClientDTO> findAll() {
        return clientService.findAll();
    }

    // The "Mi cuenta" screen reads the client's own profile (token subject is "client-{id}")
    @GetMapping("/find/{id}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #id")
    @ResponseStatus(HttpStatus.OK)
    public ClientDTO findById(@PathVariable long id) {
        return clientService.findById(id);
    }

    // cart-service and sale-service call it forwarding the caller's token. It never returns the email
    @GetMapping("/find/{id}/for-sale")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #id")
    @ResponseStatus(HttpStatus.OK)
    public ClientForSaleResponseDTO findForSaleById(@PathVariable long id) {
        return clientService.findForSaleById(id);
    }

    @GetMapping("/find/email")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public Optional<ClientDTO> findByEmail(@RequestParam String email) {
        return clientService.findByEmail(email);
    }






    /////////////////////// Post ///////////////////////




    @PostMapping("/create")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.CREATED)
    public ClientDTO create(@Valid @RequestBody ClientRequestDTO request) {
        return clientService.create(request);
    }

    @PostMapping("/loginRequest")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public LoginResponseDTO loginRequest(@Valid @RequestBody LoginDTO login, HttpServletResponse response){
        LoginResponseDTO result = clientService.loginAutentification(login);
        setTokenCookie(response, "bn_client_token", result.getToken(), Duration.ofMillis(JwtUtils.DURACION_TOKEN_MS));
        return result;
    }

    // A visitor without an account gets a guest token in its own cookie (7 days) so it can use the cart
    @PostMapping("/guest")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void guest(HttpServletResponse response) {
        setTokenCookie(response, "bn_guest_token", jwtUtils.guestTokenCreation(),
                Duration.ofMillis(JwtUtils.DURACION_TOKEN_INVITADO_MS));
    }

    /////////////////////// Put ///////////////////////


    // A client can edit only its own account (token subject is "client-{id}"); an admin can edit any
    @PutMapping("/update/{id}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #id")
    @ResponseStatus(HttpStatus.OK)
    public ClientDTO update(@PathVariable long id, @Valid @RequestBody ClientRequestDTO request) {
        return clientService.update(id, request);
    }



    /////////////////////// Delete ///////////////////////


    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        clientService.delete(id);
    }

    // The browser cannot delete an HttpOnly cookie. DELETE, so another site cannot trigger it with a form
    @DeleteMapping("/logout")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        setTokenCookie(response, "bn_client_token", "", Duration.ZERO);
    }


    // api-gateway turns these cookies into the Authorization header
    private void setTokenCookie(HttpServletResponse response, String name, String token, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString());
    }
}
