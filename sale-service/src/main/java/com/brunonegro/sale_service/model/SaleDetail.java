package com.brunonegro.sale_service.model;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.*;

/*
 * Foto inmutable de una linea del carrito al momento de la venta.
 * Nombre y precios se copian: si despues cambian en product-service, la venta no se entera.
 */
@Entity
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class SaleDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idSaleDetail;
    private int detailIndex;

    @Column(nullable = false)
    private Long idProduct;

    @Column(nullable = false)
    private String productName;

    @Column(nullable = false)
    private int productQuantity;

    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal subtotal;

    //Sin nullable = false ni primitivos: las ventas anteriores no tienen estos datos
    @Column(precision = 15, scale = 2)
    private BigDecimal listPrice;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;
}