package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Venta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select venta from Venta venta where venta.id = :id")
    Optional<Venta> buscarParaActualizar(@Param("id") Long id);

    List<Venta> findByUsuarioId(Long usuarioId);
    List<Venta> findByFechaBetween(LocalDateTime inicio, LocalDateTime fin);

    @Query("""
            select producto.id as id, producto.nombre as nombre, count(producto.id) as unidades
            from Venta venta join venta.productos producto
            where venta.sucursal.id = :sucursalId and venta.fecha >= :inicio and venta.fecha < :fin
            group by producto.id, producto.nombre
            order by unidades desc, producto.nombre, producto.id
            """)
    List<Demanda> demandaProductos(@Param("sucursalId") Long sucursalId, @Param("inicio") LocalDateTime inicio,
                                  @Param("fin") LocalDateTime fin);

    @Query("""
            select servicio.id as id, servicio.nombre as nombre, count(servicio.id) as unidades
            from Venta venta join venta.servicios servicio
            where venta.sucursal.id = :sucursalId and venta.fecha >= :inicio and venta.fecha < :fin
            group by servicio.id, servicio.nombre
            order by unidades desc, servicio.nombre, servicio.id
            """)
    List<Demanda> demandaServicios(@Param("sucursalId") Long sucursalId, @Param("inicio") LocalDateTime inicio,
                                  @Param("fin") LocalDateTime fin);

    @Query("""
            select extract(year from venta.fecha) as anio, extract(month from venta.fecha) as mes,
                   extract(day from venta.fecha) as dia, count(venta.id) as compras,
                   coalesce(sum(venta.total), 0) as monto
            from Venta venta
            where venta.sucursal.id = :sucursalId and venta.fecha >= :inicio and venta.fecha < :fin
            group by extract(year from venta.fecha), extract(month from venta.fecha), extract(day from venta.fecha)
            order by anio, mes, dia
            """)
    List<CompraDiaria> comprasDiarias(@Param("sucursalId") Long sucursalId, @Param("inicio") LocalDateTime inicio,
                                     @Param("fin") LocalDateTime fin);

    interface Demanda {
        Long getId();
        String getNombre();
        long getUnidades();
    }

    interface CompraDiaria {
        int getAnio();
        int getMes();
        int getDia();
        long getCompras();
        BigDecimal getMonto();
    }
}
