package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "comprobante",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_comprobante_pago", columnNames = "id_pago"),
                @UniqueConstraint(name = "uq_comprobante_numero", columnNames = {"tipo", "serie", "numero"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(exclude = "pago")
public class Comprobante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_comprobante", updatable = false, nullable = false)
    private Integer idComprobante;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_pago",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_comprobante_pago")
    )
    private Pago pago;

    @EqualsAndHashCode.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 7)
    private TipoComprobante tipo;

    @EqualsAndHashCode.Include
    @Column(name = "serie", nullable = false, length = 4)
    private String serie;

    @EqualsAndHashCode.Include
    @Column(name = "numero", nullable = false)
    private Integer numero;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision;

    @Column(name = "monto_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoTotal;

    @PrePersist
    public void prePersist() {
        if (this.fechaEmision == null) {
            this.fechaEmision = LocalDateTime.now();
        }
    }
}