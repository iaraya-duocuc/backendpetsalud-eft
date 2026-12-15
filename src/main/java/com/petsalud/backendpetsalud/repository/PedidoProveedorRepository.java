package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PedidoProveedorRepository extends JpaRepository<PedidoProveedor, Long> {

    boolean existsByStockIdAndEstado(Long stockId, PedidoProveedor.Estado estado);

    List<PedidoProveedor> findByStockSucursalIdOrderByIdDesc(Long sucursalId);

    Optional<PedidoProveedor> findByIdAndStockSucursalId(Long id, Long sucursalId);
}
