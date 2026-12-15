package com.petsalud.backendpetsalud.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "pedidos_proveedor")
public class PedidoProveedor {

    public enum Estado {
        PENDIENTE, RECIBIDO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    private StockSucursal stock;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @Column(nullable = false)
    private int cantidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Estado estado;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion;

    private LocalDateTime fechaRecepcion;

    protected PedidoProveedor() {
    }

    public PedidoProveedor(StockSucursal stock, LocalDateTime fechaCreacion) {
        this.stock = stock;
        this.proveedor = stock.getProveedor();
        this.cantidad = stock.getCantidadPedido();
        this.estado = Estado.PENDIENTE;
        this.fechaCreacion = fechaCreacion;
    }

    public void recibir(LocalDateTime fechaRecepcion) {
        this.estado = Estado.RECIBIDO;
        this.fechaRecepcion = fechaRecepcion;
    }

    public Long getId() {
        return id;
    }

    public StockSucursal getStock() {
        return stock;
    }

    public Proveedor getProveedor() {
        return proveedor;
    }

    public int getCantidad() {
        return cantidad;
    }

    public Estado getEstado() {
        return estado;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public LocalDateTime getFechaRecepcion() {
        return fechaRecepcion;
    }
}
