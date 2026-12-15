package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.StockSucursal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockSucursalRepository extends JpaRepository<StockSucursal, Long> {

    Optional<StockSucursal> findBySucursalIdAndProductoId(Long sucursalId, Long productoId);

    List<StockSucursal> findBySucursalIdAndProductoIdIn(Long sucursalId, Collection<Long> productosIds);

    @Query("""
            select stock from StockSucursal stock
            join fetch stock.producto producto
            where stock.sucursal.id = :sucursalId
              and (:cantidad is null or stock.cantidad < :cantidad)
            order by producto.nombre, producto.id
            """)
    List<StockSucursal> listarPorSucursal(@Param("sucursalId") Long sucursalId, @Param("cantidad") Integer cantidad);
}
