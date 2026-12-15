package com.petsalud.identidad.repository;

import com.petsalud.identidad.entity.Mascota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MascotaRepository extends JpaRepository<Mascota, Long> {
    List<Mascota> findByPropietarioId(Long propietarioId);
    boolean existsByIdAndPropietarioId(Long id, Long propietarioId);
}
