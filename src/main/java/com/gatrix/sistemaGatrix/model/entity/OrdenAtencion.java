package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orden_atencion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"cliente", "vehiculo", "recepcionista", "operario", "detalles"})
public class OrdenAtencion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_orden", updatable = false, nullable = false)
    private Integer idOrden;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_cliente",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_orden_cliente")
    )
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_vehiculo",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_orden_vehiculo")
    )
    private Vehiculo vehiculo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_recepcionista",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_orden_recepcionista")
    )
    private Empleado recepcionista;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "id_operario",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_orden_operario")
    )
    private Empleado operario;

    @Column(name = "fecha_hora_ingreso", nullable = false)
    private LocalDateTime fechaHoraIngreso;

    @Column(name = "fecha_hora_entrega_estimada")
    private LocalDateTime fechaHoraEntregaEstimada;

    @Column(name = "fecha_hora_finalizacion")
    private LocalDateTime fechaHoraFinalizacion;

    @Column(name = "fecha_hora_entrega_real")
    private LocalDateTime fechaHoraEntregaReal;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 15)
    private EstadoOrden estado;

    @Column(name = "observaciones", length = 250)
    private String observaciones;

    @Column(name = "total", nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @OneToMany(mappedBy = "ordenAtencion", fetch = FetchType.LAZY)
    @Builder.Default
    private List<DetalleOrden> detalles = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (this.fechaHoraIngreso == null) {
            this.fechaHoraIngreso = LocalDateTime.now();
        }
        if (this.estado == null) {
            this.estado = EstadoOrden.REGISTRADA;
        }
        if (this.total == null) {
            this.total = BigDecimal.ZERO;
        }
    }
}
