package com.brunonegro.sale_service.controller;

import com.brunonegro.sale_service.dto.BuyerDTO;
import com.brunonegro.sale_service.dto.SaleDTO;
import com.brunonegro.sale_service.model.Sale;
import com.brunonegro.sale_service.service.SaleService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    @Autowired
    private SaleService saleService;

    @GetMapping("/find/all")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public List<SaleDTO> findAll() {
        return saleService.findAll();
    }

    @GetMapping("/find/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public SaleDTO findById(@PathVariable Long id) {
        return saleService.findById(id);
    }

    // Clients and guests both buy. cart-service decides whose cart it is: the forwarded token only reads (and empties) the caller's own cart
    @PostMapping("/create")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleDTO create(@RequestParam Long idCarrito, @Valid @RequestBody BuyerDTO buyer) {
        return saleService.save(idCarrito, buyer);
    }

    @PutMapping("/update/{idSale}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public SaleDTO update(@PathVariable Long idSale, @RequestBody SaleDTO sale) {
        return saleService.update(idSale, sale);
    }

    @DeleteMapping("/delete/{idSale}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long idSale) {
        saleService.delete(idSale);

    }
}
