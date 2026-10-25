package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "cliente",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_cliente_documento",
                        columnNames = {"tipo_documento", "nro_documento"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente", updatable = false, nullable = false)
    private Integer idCliente;

    @Column(name = "nombre_razon", nullable = false, length = 150)
    private String nombreRazon;

    @EqualsAndHashCode.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_documento", nullable = false, length = 3)
    private TipoDocumento tipoDocumento;

    @EqualsAndHashCode.Include
    @Column(name = "nro_documento", nullable = false, length = 15)
    private String nroDocumento;

    @Column(name = "telefono", nullable = false, length = 15)
    private String telefono;

    @Column(name = "correo", length = 100)
    private String correo;
}