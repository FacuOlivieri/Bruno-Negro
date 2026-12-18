package com.brunonegro.cart_service.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idCart;
    // Only one of the two is set: idUser for a client cart, guestId (the guest token subject) for a guest cart
    private Long idUser;
    private String guestId;
    //Identifica el contenido actual del carrito: sale-service no registra dos ventas con la misma clave
    @Column(length = 36)
    private String purchaseKey;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductDetail> productList = new ArrayList<>();

    //Se llama cada vez que cambia el contenido: lo que se compre despues ya es otra compra
    public void renewPurchaseKey() {
        purchaseKey = UUID.randomUUID().toString();
    }

}
