package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "pago",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_pago_orden", columnNames = "id_orden")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"ordenAtencion", "metodoPago"})
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago", updatable = false, nullable = false)
    private Integer idPago;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_orden",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_pago_orden")
    )
    private OrdenAtencion ordenAtencion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_metodo",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_pago_metodo")
    )
    private MetodoPago metodoPago;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;

    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_pago", nullable = false, length = 12)
    private EstadoPago estadoPago;

    @Column(name = "nro_operacion", length = 30)
    private String nroOperacion;

    @PrePersist
    public void prePersist() {
        if (this.fechaHora == null) {
            this.fechaHora = LocalDateTime.now();
        }
        if (this.estadoPago == null) {
            this.estadoPago = EstadoPago.PENDIENTE;
        }
    }
}