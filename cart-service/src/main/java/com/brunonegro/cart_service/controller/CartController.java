package com.brunonegro.cart_service.controller;

import com.brunonegro.cart_service.dto.CartDTO;
import com.brunonegro.cart_service.dto.CartProductRequestDTO;
import com.brunonegro.cart_service.dto.CartRequestDTO;
import com.brunonegro.cart_service.service.CartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/carts")
public class CartController {

    @Autowired
    private CartService cartService;

    // A client can reach only its own cart (token subject is "client-{id}"), a guest only the one it created ("guest-{uuid}"); an admin can reach any

    ///////////////////////////////////      GET     ///////////////////////////////////

    @GetMapping("/find/all")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public List<CartDTO> findAll() {
        return cartService.findAll();
    }

    @GetMapping("/find/{id}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#id, authentication.name)")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO findById(@PathVariable Long id) {
        return cartService.findById(id);
    }

    @GetMapping("/find/user")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #idUser")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO findByIdUser(@RequestParam Long idUser) {
        return cartService.findByIdUser(idUser);
    }


    ///////////////////////////////////      POST       ///////////////////////////////////

    @PostMapping("/create")
    // A guest may create a cart only without idUser: it can never open one for a client id
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #request.idUser or (hasRole('GUEST') and #request.idUser == null)")
    @ResponseStatus(HttpStatus.CREATED)
    public CartDTO create(@RequestBody CartRequestDTO request, Authentication authentication) {
        return cartService.create(request, authentication.getName());
    }


    ///////////////////////////////////      PUT     ///////////////////////////////////

    @PutMapping("/add/{idCart}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#idCart, authentication.name)")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO addProductToCart(@PathVariable Long idCart, @RequestBody CartProductRequestDTO productRequest) {
        return cartService.addProductToCart(idCart, productRequest);
    }


    ///////////////////////////////////      DELETE     ///////////////////////////////////

    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#id, authentication.name)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        cartService.delete(id);
    }

    @DeleteMapping("/clear/{idCart}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#idCart, authentication.name)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@PathVariable Long idCart) {
        cartService.clear(idCart);
    }

    @DeleteMapping("/delete/{idCart}/product/{idProduct}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#idCart, authentication.name)")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO deleteProductFromList(@PathVariable Long idCart, @PathVariable Long idProduct) {
        return cartService.deleteProductFromList(idCart, idProduct);
    }
}