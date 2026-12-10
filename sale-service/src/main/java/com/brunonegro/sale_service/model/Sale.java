package com.brunonegro.sale_service.model;


import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idSale;
    private LocalDate saleDate;

    private Long idCart;
    //Null si compro un invitado
    private Long IdClient;
    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal totalPrice;

    //Foto del comprador al momento de la venta. Null en las ventas viejas, que no guardaban contacto
    private String firstName;
    private String surname;
    private String email;
    private String cellPhone;
    private String address;

    //orphanRemoval = true -> al reemplazar la lista, las lineas viejas se borran de la BD
    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("detailIndex ASC")
    private List<SaleDetail> details = new ArrayList<>();

}