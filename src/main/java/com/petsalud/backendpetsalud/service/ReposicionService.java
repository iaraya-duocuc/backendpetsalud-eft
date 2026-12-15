package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.PedidoProveedor.Estado;
import com.petsalud.backendpetsalud.entity.Proveedor;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.repository.PedidoProveedorRepository;
import com.petsalud.backendpetsalud.repository.ProveedorRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReposicionService {

    private final PedidoProveedorRepository pedidos;
    private final ProveedorRepository proveedores;
    private final StockSucursalRepository stocks;
    private final SucursalRepository sucursales;

    public ReposicionService(PedidoProveedorRepository pedidos, ProveedorRepository proveedores,
                             StockSucursalRepository stocks, SucursalRepository sucursales) {
        this.pedidos = pedidos;
        this.proveedores = proveedores;
        this.stocks = stocks;
        this.sucursales = sucursales;
    }

    public List<Proveedor> listarProveedores() {
        return proveedores.findAllByOrderByNombreAscIdAsc();
    }

    public Proveedor crearProveedor(String nombre) {
        if (nombre == null || nombre.isBlank() || nombre.strip().length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica un nombre de proveedor válido");
        }
        return proveedores.save(new Proveedor(nombre.strip()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Regla configurar(Long sucursalId, Long productoId, Long proveedorId, int umbral, int cantidadPedido) {
        if (proveedorId == null || umbral < 0 || cantidadPedido <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica proveedor, umbral no negativo y cantidad positiva");
        }
        bloquearSucursal(sucursalId);
        StockSucursal stock = stocks.findBySucursalIdAndProductoId(sucursalId, productoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Stock no registrado en la sucursal"));
        Proveedor proveedor = proveedores.findById(proveedorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proveedor no encontrado"));

        stock.configurarReposicion(proveedor, umbral, cantidadPedido);
        generarSiCorresponde(stock);
        return new Regla(sucursalId, productoId, proveedorId, umbral, cantidadPedido);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void generarSiCorresponde(StockSucursal stock) {
        // Todos los cambios de stock y de pedidos se realizan bajo el bloqueo de la sucursal.
        if (stock.getUmbral() != null && stock.getCantidad() < stock.getUmbral()
                && !pedidos.existsByStockIdAndEstado(stock.getId(), Estado.PENDIENTE)) {
            pedidos.save(new PedidoProveedor(stock, LocalDateTime.now()));
        }
    }

    @Transactional(readOnly = true)
    public List<Pedido> listarPedidos(Long sucursalId) {
        if (!sucursales.existsById(sucursalId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada");
        }
        return pedidos.findByStockSucursalIdOrderByIdDesc(sucursalId).stream()
                .map(pedido -> respuesta(sucursalId, pedido))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Pedido recibir(Long sucursalId, Long pedidoId) {
        bloquearSucursal(sucursalId);
        PedidoProveedor pedido = pedidos.findByIdAndStockSucursalId(pedidoId, sucursalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado en la sucursal"));
        if (pedido.getEstado() == Estado.PENDIENTE) {
            StockSucursal stock = pedido.getStock();
            if (pedido.getCantidad() > Integer.MAX_VALUE - stock.getCantidad()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La recepción supera el stock máximo");
            }
            stock.actualizarCantidad(stock.getCantidad() + pedido.getCantidad());
            pedido.recibir(LocalDateTime.now());
            generarSiCorresponde(stock);
        }
        return respuesta(sucursalId, pedido);
    }

    private void bloquearSucursal(Long sucursalId) {
        sucursales.buscarParaActualizar(sucursalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada"));
    }

    private Pedido respuesta(Long sucursalId, PedidoProveedor pedido) {
        Proveedor proveedor = pedido.getProveedor();
        return new Pedido(pedido.getId(), sucursalId, pedido.getStock().getProducto().getId(), proveedor.getId(),
                proveedor.getNombre(), pedido.getCantidad(), pedido.getEstado(),
                pedido.getFechaCreacion(), pedido.getFechaRecepcion());
    }

    public record Regla(Long sucursalId, Long productoId, Long proveedorId, int umbral, int cantidadPedido) {}
    public record Pedido(Long id, Long sucursalId, Long productoId, Long proveedorId, String proveedor,
                         int cantidad, Estado estado, LocalDateTime fechaCreacion, LocalDateTime fechaRecepcion) {}
}
