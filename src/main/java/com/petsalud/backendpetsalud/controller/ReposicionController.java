package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Proveedor;
import com.petsalud.backendpetsalud.service.ReposicionService;
import com.petsalud.backendpetsalud.service.ReposicionService.Pedido;
import com.petsalud.backendpetsalud.service.ReposicionService.Regla;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
public class ReposicionController {

    private final ReposicionService reposicion;

    public ReposicionController(ReposicionService reposicion) {
        this.reposicion = reposicion;
    }

    @GetMapping("/api/proveedores")
    public List<Proveedor> listarProveedores() {
        return reposicion.listarProveedores();
    }

    @PostMapping("/api/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    public Proveedor crearProveedor(@RequestBody NuevoProveedor datos) {
        return reposicion.crearProveedor(datos.nombre());
    }

    @PutMapping("/api/sucursales/{sucursalId}/stock/{productoId}/reposicion")
    public Regla configurar(@PathVariable Long sucursalId, @PathVariable Long productoId,
                            @RequestBody Configuracion datos) {
        if (datos.umbral() == null || datos.cantidadPedido() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el umbral y la cantidad del pedido");
        }
        int umbral;
        int cantidad;
        try {
            umbral = datos.umbral().intValueExact();
            cantidad = datos.cantidadPedido().intValueExact();
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El umbral y la cantidad deben ser enteros");
        }
        return reposicion.configurar(sucursalId, productoId, datos.proveedorId(), umbral, cantidad);
    }

    @GetMapping("/api/sucursales/{sucursalId}/pedidos-proveedor")
    public List<Pedido> listarPedidos(@PathVariable Long sucursalId) {
        return reposicion.listarPedidos(sucursalId);
    }

    @PutMapping("/api/sucursales/{sucursalId}/pedidos-proveedor/{pedidoId}/recepcion")
    public Pedido recibir(@PathVariable Long sucursalId, @PathVariable Long pedidoId) {
        return reposicion.recibir(sucursalId, pedidoId);
    }

    public record NuevoProveedor(String nombre) {}
    public record Configuracion(Long proveedorId, BigDecimal umbral, BigDecimal cantidadPedido) {}
}
