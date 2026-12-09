package com.brunonegro.sale_service.service;

import com.brunonegro.sale_service.dto.BuyerDTO;
import com.brunonegro.sale_service.dto.CartDTO;
import com.brunonegro.sale_service.dto.ProductDetailDTO;
import com.brunonegro.sale_service.dto.SaleDTO;
import com.brunonegro.sale_service.exception.EmptyCartException;
import com.brunonegro.sale_service.exception.SaleNotFoundException;
import com.brunonegro.sale_service.exception.UnavailableProductException;
import com.brunonegro.sale_service.mapper.SaleMapper;
import com.brunonegro.sale_service.model.Sale;
import com.brunonegro.sale_service.repository.ICartAPI;
import com.brunonegro.sale_service.repository.ISaleRepository;
import com.brunonegro.sale_service.validator.CartValidator;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class SaleService implements ISaleService {


    @Autowired
    private ISaleRepository saleRepository;

    //Solo para vaciar el carrito despues del commit (clearCartAfterCommit ya tolera la falla)
    @Autowired
    private ICartAPI cartAPI;

    @Autowired
    private CartValidator cartValidator;

    ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

    //Lee solo de la BD de ventas: el carrito ya no se consulta, las lineas estan congeladas
    @Override
    @Transactional(readOnly = true)
    public SaleDTO findById(long id) {
        Sale foundSale = saleRepository.findById(id)
                .orElseThrow(() -> new SaleNotFoundException("No se encuentra la venta en la base de datos"));

        return SaleMapper.toDto(foundSale);
    }


    @Override
    @Transactional(readOnly = true)
    public List<SaleDTO> findAll() {
        List<Sale> sales = saleRepository.findAll();

        if (sales.isEmpty()) {
            throw new SaleNotFoundException("No se encuentran ventas registradas");
        }

        List<SaleDTO> salesDTOS = new ArrayList<>();

        for (Sale sale : sales) {
            salesDTOS.add(SaleMapper.toDto(sale));
        }

        return salesDTOS;
    }

    @Override
    @Transactional
    public SaleDTO save(Long idCart, BuyerDTO buyer) {
        CartDTO foundCart = cartValidator.findOrThrow(idCart);
        validateNotEmpty(foundCart, idCart);
        validateAllAvailable(foundCart);

        Sale sale = new Sale();
        sale.setIdCart(idCart);
        sale.setSaleDate(LocalDate.now());
        applyBuyer(sale, buyer);
        applyCartSnapshot(sale, foundCart);

        //save devuelve la entidad ya con su id: no hace falta volver a buscarla
        Sale savedSale = saleRepository.save(sale);

        clearCartAfterCommit(idCart);

        return SaleMapper.toDto(savedSale);
    }


    @Override
    @Transactional
    public void delete(Long idSale) {
        Sale sale = saleRepository.findById(idSale)
                .orElseThrow(() -> new SaleNotFoundException("No se encuentra la venta en la base de datos"));
        saleRepository.delete(sale);
    }


    //Vuelve a congelar la venta a partir del carrito indicado; nunca confia en precios que manda el cliente. El comprador no cambia
    @Override
    @Transactional
    public SaleDTO update(Long idSale, SaleDTO sale) {
        Sale saleToUpdate = saleRepository.findById(idSale)
                .orElseThrow(() -> new SaleNotFoundException("No se encuentra la venta en la base de datos"));

        CartDTO foundCart = cartValidator.findOrThrow(sale.getIdCart());
        validateNotEmpty(foundCart, sale.getIdCart());
        validateAllAvailable(foundCart);

        if (sale.getSaleDate() != null) {
            saleToUpdate.setSaleDate(sale.getSaleDate());
        }
        saleToUpdate.setIdCart(sale.getIdCart());
        applyCartSnapshot(saleToUpdate, foundCart);

        Sale updatedSale = saleRepository.save(saleToUpdate);

        return SaleMapper.toDto(updatedSale);
    }


    ////////////////////////////////  Foto del carrito  ////////////////////////////////

    //Corta antes de guardar nada: una venta sin productos no tiene sentido
    private void validateNotEmpty(CartDTO cart, Long idCart) {
        if (cart.getProductList() == null || cart.getProductList().isEmpty()) {
            throw new EmptyCartException(idCart);
        }
    }

    //Corta si alguna linea es de un producto que ya no existe: el cliente tiene que quitarla del carrito
    private void validateAllAvailable(CartDTO cart) {
        if (cart.getProductList().stream().anyMatch(line -> !line.isAvailable())) {
            throw new UnavailableProductException();
        }
    }

    //Guarda la foto del comprador: la venta no vuelve a consultar a client-service
    private void applyBuyer(Sale sale, BuyerDTO buyer) {
        sale.setFirstName(buyer.getFirstName());
        sale.setSurname(buyer.getSurname());
        sale.setEmail(buyer.getEmail());
        sale.setCellPhone(buyer.getCellPhone());
        sale.setAddress(buyer.getAddress());
    }

    //Copia cliente (null si es un invitado), total y lineas del carrito a la venta. Reemplaza las lineas anteriores si las habia
    private void applyCartSnapshot(Sale sale, CartDTO cart) {
        sale.setIdClient(cart.getIdUser());
        sale.setTotalPrice(cart.getTotal());

        //orphanRemoval = true -> clear() borra de la BD las lineas viejas
        sale.getDetails().clear();
        for (ProductDetailDTO cartLine : cart.getProductList()) {
            sale.getDetails().add(SaleMapper.toDetailEntity(cartLine, sale));
        }
    }


    ////////////////////////////////  Vaciado del carrito  ////////////////////////////////

    /*
     * El carrito vive en otra base: no hay una transaccion que cubra venta y carrito juntos.
     * Por eso se vacia recien DESPUES del commit de la venta:
     *  - si el commit falla, nunca se llega a vaciar -> el cliente no pierde su carrito.
     *  - si cart-service falla, la venta ya quedo guardada con su foto -> se loguea y no se revierte.
     */
    private void clearCartAfterCommit(Long idCart) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    cartAPI.clear(idCart);
                } catch (FeignException e) {
                    log.warn("Sale saved but cart {} could not be cleared: {}", idCart, e.getMessage());
                }
            }
        });
    }

}
