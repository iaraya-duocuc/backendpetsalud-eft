package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Venta;

import java.util.List;
import java.util.Optional;

public interface VentaService {
    Venta realizarVenta(Long usuarioId, Long sucursalId, List<Long> productosIds, List<Long> serviciosIds);
    Optional<Venta> obtenerVentaPorId(Long id);
    List<Venta> listarVentasPorUsuario(Long usuarioId);
    List<Venta> listarTodasLasVentas();
}
