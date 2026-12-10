package com.brunonegro.product_service.controller;

import com.brunonegro.product_service.dto.BulkDiscountRequestDTO;
import com.brunonegro.product_service.dto.BulkPriceRequestDTO;
import com.brunonegro.product_service.dto.ProductDTO;
import com.brunonegro.product_service.dto.ProductRequestDTO;
import com.brunonegro.product_service.dto.ProductSummaryDTO;
import com.brunonegro.product_service.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    ///////////////////////////////////      GET: Filtro de Productos COMPLETOS     ///////////////////////////////////

    @GetMapping("/find/all")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findAll() {
        return productService.findAll();
    }

    @GetMapping("/find/{id}")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public ProductDTO findById(@PathVariable int id) {
        return productService.findById(id);
    }

    //Varios productos en una sola llamada (la usa cart-service). Los ids que no existen no vuelven
    //"/find/ids" es literal, asi que Spring lo prefiere antes que "/find/{id}"
    @GetMapping("/find/ids")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findAllByIds(@RequestParam List<Integer> ids) {
        return productService.findAllByIds(ids);
    }

    @GetMapping("/find/code")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public ProductDTO findByCode(@RequestParam String code) {
        return productService.findByCode(code);
    }


    @GetMapping("/find/filter")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findByCategoryAndBrand(@RequestParam String brand,
                                             @RequestParam String category) {
        return productService.findAllByCategoryAndBrand(category, brand);
    }

    @GetMapping("/find/category")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findByCategory(@RequestParam String category) {
        return productService.findAllByCategory(category);
    }


    ///////////////////////////////////      GET: Filtro de Productos SUMMARY     ///////////////////////////////////

    @GetMapping("/find/summary/all")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductSummaryDTO> findAllSummary() {
        return productService.findAllSummary();
    }

    @GetMapping("/find/summary/{id}")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public ProductSummaryDTO findSummaryById(@PathVariable int id) {
        return productService.findSummaryById(id);
    }



    ///////////////////////////////////      POST       ///////////////////////////////////

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDTO create(@RequestBody ProductRequestDTO request) {
        return productService.create(request);
    }


    ///////////////////////////////////      PUT     ///////////////////////////////////

    @PutMapping("/update/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public ProductDTO update(@PathVariable int id, @RequestBody ProductRequestDTO request) {
        return productService.update(id, request);
    }

    //Cambios masivos por categoria o marca: devuelven cuantos productos cambiaron
    @PutMapping("/bulk/prices")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public int updatePrices(@RequestBody BulkPriceRequestDTO request) {
        return productService.updatePrices(request);
    }

    @PutMapping("/bulk/discounts")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public int updateDiscounts(@RequestBody BulkDiscountRequestDTO request) {
        return productService.updateDiscounts(request);
    }

    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        productService.delete(id);
    }
}
