package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "detalle_orden")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"ordenAtencion", "servicio"})
public class DetalleOrden {

    @EmbeddedId
    @Builder.Default
    private DetalleOrdenId id = new DetalleOrdenId();

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("idOrden")
    @JoinColumn(
            name = "id_orden",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_detalle_orden_orden")
    )
    private OrdenAtencion ordenAtencion;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("idServicio")
    @JoinColumn(
            name = "id_servicio",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_detalle_orden_servicio")
    )
    private Servicio servicio;

    @Column(name = "cantidad", nullable = false)
    private Short cantidad;

    @Column(name = "precio_aplicado", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioAplicado;

    @Column(name = "subtotal", insertable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;
}
