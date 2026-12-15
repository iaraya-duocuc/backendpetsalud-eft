package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class StockSucursalService {

    private final StockSucursalRepository stock;
    private final SucursalRepository sucursales;
    private final ProductoRepository productos;
    private final ReposicionService reposicion;

    public StockSucursalService(StockSucursalRepository stock, SucursalRepository sucursales,
                                ProductoRepository productos, ReposicionService reposicion) {
        this.stock = stock;
        this.sucursales = sucursales;
        this.productos = productos;
        this.reposicion = reposicion;
    }

    @Transactional(readOnly = true)
    public List<Existencia> listar(Long sucursalId, Integer cantidad) {
        if (cantidad != null && cantidad < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El umbral de stock debe ser mayor o igual a cero");
        }
        if (!sucursales.existsById(sucursalId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada");
        }
        return stock.listarPorSucursal(sucursalId, cantidad).stream()
                .map(existencia -> respuesta(sucursalId, existencia))
                .toList();
    }

    @Transactional(readOnly = true)
    public Existencia consultar(Long sucursalId, Long productoId) {
        return stock.findBySucursalIdAndProductoId(sucursalId, productoId)
                .map(existencia -> respuesta(sucursalId, existencia))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Stock no registrado en la sucursal"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Existencia fijarCantidad(Long sucursalId, Long productoId, Integer cantidad) {
        if (cantidad == null || cantidad < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La cantidad debe ser mayor o igual a cero");
        }
        // El bloqueo de la sucursal serializa también la creación de una existencia que aún no tiene fila.
        Sucursal sucursal = sucursales.buscarParaActualizar(sucursalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada"));
        Producto producto = productos.findById(productoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado"));

        StockSucursal existencia = stock.findBySucursalIdAndProductoId(sucursalId, productoId)
                .orElseGet(() -> new StockSucursal(sucursal, producto, cantidad));
        existencia.actualizarCantidad(cantidad);
        StockSucursal guardada = stock.save(existencia);
        reposicion.generarSiCorresponde(guardada);
        return respuesta(sucursalId, guardada);
    }

    private Existencia respuesta(Long sucursalId, StockSucursal existencia) {
        Producto producto = existencia.getProducto();
        return new Existencia(sucursalId, producto.getId(), producto.getNombre(), existencia.getCantidad());
    }

    public record Existencia(Long sucursalId, Long productoId, String nombreProducto, int cantidad) {}
}
