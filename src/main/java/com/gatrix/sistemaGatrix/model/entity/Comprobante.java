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
@ToString(exclude = {"pago", "instantanea"})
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

    @Column(name = "instantanea", columnDefinition = "bytea", updatable = false)
    @Setter(AccessLevel.NONE)
    private byte[] instantanea;

    public void conservarInstantanea(byte[] valor) {
        if (instantanea != null) throw new IllegalStateException("El comprobante ya tiene instantánea.");
        instantanea = valor.clone();
    }

    public byte[] getInstantanea() {
        return instantanea == null ? null : instantanea.clone();
    }

    @PrePersist
    public void prePersist() {
        if (instantanea == null || fechaEmision == null) {
            throw new IllegalStateException("Una nueva emisión requiere fecha e instantánea.");
        }
    }
}
