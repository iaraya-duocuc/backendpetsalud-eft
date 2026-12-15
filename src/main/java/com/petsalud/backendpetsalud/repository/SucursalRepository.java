package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Sucursal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SucursalRepository extends JpaRepository<Sucursal, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sucursal s where s.id = :id")
    Optional<Sucursal> buscarParaActualizar(@Param("id") Long id);

    List<Sucursal> findAllByOrderByNombreAscIdAsc();
}
