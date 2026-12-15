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
@Table(name = "expedientes_medicos")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpedienteMedico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime fecha;

    private String descripcion;

    private String diagnostico;

    private String tratamiento;

    @Column(length = 4000)
    private String vacunaciones;

    @Column(length = 4000)
    private String resultadosLaboratorio;

    private LocalDate fechaProximoControl;
    private LocalDate fechaProximaVacuna;
    private LocalDate fechaProximaDesparasitacion;

    // Relaciones
    @ManyToOne
    @JoinColumn(name = "mascota_id")
    @JsonIncludeProperties({"id", "nombre"})
    private Mascota mascota;

    @ManyToOne
    @JoinColumn(name = "veterinario_id")
    @JsonIncludeProperties({"id", "nombre", "apellido"})
    private Usuario veterinario;
}
