package com.gatrix.sistemaGatrix.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "usuario",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_usuario_empleado", columnNames = "id_empleado"),
                @UniqueConstraint(name = "uq_usuario_nombre", columnNames = "nombre_usuario")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(exclude = {"empleado", "claveHash"})
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario", updatable = false, nullable = false)
    private Integer idUsuario;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(
            name = "id_empleado",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_usuario_empleado")
    )
    private Empleado empleado;

    @EqualsAndHashCode.Include
    @Column(name = "nombre_usuario", nullable = false, length = 30)
    private String nombreUsuario;

    @Column(name = "clave_hash", nullable = false)
    private String claveHash;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "ultimo_acceso")
    private LocalDateTime ultimoAcceso;

    @PrePersist
    public void prePersist() {
        if (this.fechaCreacion == null) {
            this.fechaCreacion = LocalDateTime.now();
        }
    }
}
