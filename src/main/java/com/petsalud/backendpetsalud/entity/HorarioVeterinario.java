package com.petsalud.backendpetsalud.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(name = "horarios_veterinarios", uniqueConstraints = @UniqueConstraint(
        name = "uk_horario_veterinario_inicio", columnNames = {"veterinario_id", "inicio"}))
public class HorarioVeterinario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "veterinario_id", nullable = false)
    private Usuario veterinario;

    @Column(nullable = false)
    private LocalDateTime inicio;

    protected HorarioVeterinario() {
    }

    public HorarioVeterinario(Sucursal sucursal, Usuario veterinario, LocalDateTime inicio) {
        this.sucursal = sucursal;
        this.veterinario = veterinario;
        this.inicio = inicio;
    }

    public Long getId() {
        return id;
    }

    public Sucursal getSucursal() {
        return sucursal;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }
}
