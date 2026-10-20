package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "metodo_pago",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_metodo_pago_nombre", columnNames ="nombre")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString
public class MetodoPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_metodo", updatable = false, nullable = false)
    private Integer idMetodo;

    @EqualsAndHashCode.Include
    @Column(name = "nombre", nullable = false, length = 20)
    private String nombre;
}
