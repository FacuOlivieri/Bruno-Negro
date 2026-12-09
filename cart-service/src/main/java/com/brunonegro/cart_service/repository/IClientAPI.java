package com.brunonegro.cart_service.repository;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;

@FeignClient(name = "client-service")
public interface IClientAPI {

    // Only checks that the client exists (404 if not). for-sale lets in the owner or an admin (the caller's token is forwarded) and does not return the email
    @GetMapping("/api/clients/find/{id}/for-sale")
    void checkExists(@PathVariable long id);


}
