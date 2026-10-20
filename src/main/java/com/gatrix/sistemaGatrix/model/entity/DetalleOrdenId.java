package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@ToString
public class DetalleOrdenId implements Serializable{
    @Column(name = "id_orden")
    private Integer idOrden;

    @Column(name = "id_servicio")
    private Integer idServicio;
}
