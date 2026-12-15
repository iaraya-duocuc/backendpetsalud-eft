package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Proveedor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    List<Proveedor> findAllByOrderByNombreAscIdAsc();
}
