package com.petsalud.backendpetsalud.entity;


import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "notificaciones", uniqueConstraints = @UniqueConstraint(
        name = "uk_recordatorio_mascota_tipo_fecha", columnNames = {"mascota_id", "tipo_recordatorio", "fecha_recordatorio"}))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notificacion {

    public enum TipoRecordatorio {
        CONTROL, VACUNA, DESPARASITACION
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 400)
    private String mensaje;

    private String tipo; // Ejemplos: "Promoción", "Recordatorio", "Evento"

    private LocalDateTime fecha;

    private Boolean leida;

    @Column(name = "mascota_id")
    private Long mascotaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_recordatorio")
    private TipoRecordatorio tipoRecordatorio;

    @Column(name = "fecha_recordatorio")
    private LocalDate fechaRecordatorio;

    // Relaciones
    @ManyToOne
    @JoinColumn(name = "usuario_id")
    @JsonIncludeProperties({"id", "nombre", "apellido"})
    private Usuario usuario;
}
