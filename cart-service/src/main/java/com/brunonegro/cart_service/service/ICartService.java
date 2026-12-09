package com.brunonegro.cart_service.service;

import com.brunonegro.cart_service.dto.CartDTO;
import com.brunonegro.cart_service.dto.CartProductRequestDTO;
import com.brunonegro.cart_service.dto.CartRequestDTO;

import java.util.List;

public interface ICartService {

    List<CartDTO> findAll();

    CartDTO findById(Long id);

    boolean isOwner(Long idCart, String username);

    CartDTO findByIdUser(Long idUser);

    CartDTO create(CartRequestDTO request, String username);

    void delete(Long id);

    void clear(Long idCart);

    CartDTO addProductToCart(Long idCart, CartProductRequestDTO productRequest);

    CartDTO deleteProductFromList(Long idCart, Long idProduct);
}