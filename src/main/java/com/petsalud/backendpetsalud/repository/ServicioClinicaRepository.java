package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.ServicioClinica;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServicioClinicaRepository extends JpaRepository<ServicioClinica, Long> {

    List<ServicioClinica> findAllByOrderByNombreAscIdAsc();
}
