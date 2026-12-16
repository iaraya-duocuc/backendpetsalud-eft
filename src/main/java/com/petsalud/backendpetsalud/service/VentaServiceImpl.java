package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.ServicioClinica;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.error.ConflictoOperacion;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.ServicioClinicaRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class VentaServiceImpl implements VentaService {

    private final VentaRepository ventaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursales;
    private final StockSucursalRepository stockSucursal;
    private final ReposicionService reposicion;
    private final ServicioClinicaRepository servicios;
    private final RecompensaService recompensas;

    public VentaServiceImpl(VentaRepository ventaRepository, UsuarioRepository usuarioRepository,
                            ProductoRepository productoRepository, SucursalRepository sucursales,
                            StockSucursalRepository stockSucursal, ReposicionService reposicion,
                            ServicioClinicaRepository servicios, RecompensaService recompensas) {
        this.ventaRepository = ventaRepository;
        this.usuarioRepository = usuarioRepository;
        this.productoRepository = productoRepository;
        this.sucursales = sucursales;
        this.stockSucursal = stockSucursal;
        this.reposicion = reposicion;
        this.servicios = servicios;
        this.recompensas = recompensas;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Venta realizarVenta(Long usuarioId, Long sucursalId, List<Long> productosIds, List<Long> serviciosIds) {
        if (productosIds == null || serviciosIds == null || (productosIds.isEmpty() && serviciosIds.isEmpty())
                || Stream.concat(productosIds.stream(), serviciosIds.stream()).anyMatch(id -> id == null || id <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica al menos un producto o servicio válido");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        // El mismo bloqueo protege los ajustes administrativos y las ventas de esta sucursal.
        Sucursal sucursal = sucursales.buscarParaActualizar(sucursalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada"));
        Map<Long, Integer> cantidades = productosIds.stream()
                .collect(Collectors.toMap(Function.identity(), id -> 1, Integer::sum));
        Map<Long, Producto> productos = productoRepository.findAllById(cantidades.keySet()).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));
        if (productos.size() != cantidades.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Algunos productos no fueron encontrados");
        }
        Map<Long, StockSucursal> existencias = stockSucursal
                .findBySucursalIdAndProductoIdIn(sucursalId, cantidades.keySet()).stream()
                .collect(Collectors.toMap(existencia -> existencia.getProducto().getId(), Function.identity()));

        Map<Long, ServicioClinica> serviciosPorId = servicios.findAllById(serviciosIds.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(ServicioClinica::getId, Function.identity()));
        if (!serviciosPorId.keySet().containsAll(serviciosIds)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Algunos servicios no fueron encontrados");
        }
        List<ServicioClinica> serviciosVendidos = serviciosIds.stream().map(serviciosPorId::get).toList();
        BigDecimal total = serviciosVendidos.stream().map(ServicioClinica::getPrecio)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        for (Map.Entry<Long, Integer> item : cantidades.entrySet()) {
            Long productoId = item.getKey();
            int cantidad = item.getValue();
            Producto producto = productos.get(productoId);
            StockSucursal existencia = existencias.get(productoId);
            if (existencia == null || existencia.getCantidad() < cantidad) {
                int disponibles = existencia == null ? 0 : existencia.getCantidad();
                throw new ConflictoOperacion("STOCK_INSUFICIENTE", "Stock insuficiente",
                        "En esta sucursal quedan %d unidades de «%s» y solicitaste %d."
                                .formatted(disponibles, producto.getNombre(), cantidad));
            }
            if (producto.getPrecio() == null || producto.getPrecio().signum() < 0) {
                throw new ConflictoOperacion("PRECIO_INVALIDO", "Precio no disponible",
                        "El producto «" + producto.getNombre() + "» no tiene un precio válido.");
            }
            total = total.add(producto.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
        }
        cantidades.forEach((id, cantidad) -> {
            StockSucursal existencia = existencias.get(id);
            existencia.actualizarCantidad(existencia.getCantidad() - cantidad);
            reposicion.generarSiCorresponde(existencia);
        });

        Venta venta = Venta.builder()
                .usuario(usuario)
                .sucursal(sucursal)
                .productos(productosIds.stream().map(productos::get).toList())
                .servicios(serviciosVendidos)
                .total(total)
                .fecha(LocalDateTime.now())
                .build();
        Venta confirmada = ventaRepository.save(venta);
        recompensas.abonarPorVenta(confirmada.getId());
        return confirmada;
    }

    @Override
    public Optional<Venta> obtenerVentaPorId(Long id) {
        return ventaRepository.findById(id);
    }

    @Override
    public List<Venta> listarVentasPorUsuario(Long usuarioId) {
        return ventaRepository.findByUsuarioId(usuarioId);
    }

    @Override
    public List<Venta> listarTodasLasVentas() {
        return ventaRepository.findAll();
    }
}

