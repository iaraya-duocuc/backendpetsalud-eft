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
import org.hibernate.annotations.Check;

@Entity
@Table(name = "stock_sucursal", uniqueConstraints = @UniqueConstraint(
        name = "uk_stock_sucursal_producto", columnNames = {"sucursal_id", "producto_id"}))
@Check(constraints = "cantidad >= 0")
public class StockSucursal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(nullable = false)
    private int cantidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    private Integer umbral;
    private Integer cantidadPedido;

    protected StockSucursal() {
    }

    public StockSucursal(Sucursal sucursal, Producto producto, int cantidad) {
        this.sucursal = sucursal;
        this.producto = producto;
        this.cantidad = cantidad;
    }

    public Long getId() {
        return id;
    }

    public Proveedor getProveedor() {
        return proveedor;
    }

    public Integer getUmbral() {
        return umbral;
    }

    public Integer getCantidadPedido() {
        return cantidadPedido;
    }

    public void configurarReposicion(Proveedor proveedor, int umbral, int cantidadPedido) {
        this.proveedor = proveedor;
        this.umbral = umbral;
        this.cantidadPedido = cantidadPedido;
    }

    public Producto getProducto() {
        return producto;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void actualizarCantidad(int cantidad) {
        this.cantidad = cantidad;
    }
}
