package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReporteVentasService {

    private final VentaRepository ventas;
    private final SucursalRepository sucursales;

    public ReporteVentasService(VentaRepository ventas, SucursalRepository sucursales) {
        this.ventas = ventas;
        this.sucursales = sucursales;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Reporte consultar(Long sucursalId, LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde) || hasta.equals(LocalDate.MAX)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El período indicado no es válido");
        }
        if (!sucursales.existsById(sucursalId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada");
        }
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime fin = hasta.plusDays(1).atStartOfDay();

        List<Demanda> productos = ventas.demandaProductos(sucursalId, inicio, fin).stream()
                .map(fila -> new Demanda(fila.getId(), fila.getNombre(), fila.getUnidades()))
                .toList();
        List<Demanda> servicios = ventas.demandaServicios(sucursalId, inicio, fin).stream()
                .map(fila -> new Demanda(fila.getId(), fila.getNombre(), fila.getUnidades()))
                .toList();
        List<CompraDiaria> tendencia = ventas.comprasDiarias(sucursalId, inicio, fin).stream()
                .map(fila -> new CompraDiaria(LocalDate.of(fila.getAnio(), fila.getMes(), fila.getDia()),
                        fila.getCompras(), fila.getMonto()))
                .toList();
        return new Reporte(sucursalId, desde, hasta, productos, servicios, tendencia);
    }

    public record Reporte(Long sucursalId, LocalDate desde, LocalDate hasta, List<Demanda> productos,
                          List<Demanda> servicios, List<CompraDiaria> tendenciaDiaria) {}
    public record Demanda(Long id, String nombre, long unidades) {}
    public record CompraDiaria(LocalDate fecha, long compras, BigDecimal monto) {}
}
