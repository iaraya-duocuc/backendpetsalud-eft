package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.HorarioVeterinario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface HorarioVeterinarioRepository extends JpaRepository<HorarioVeterinario, Long> {

    List<HorarioVeterinario> findBySucursalIdAndVeterinarioIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(
            Long sucursalId, Long veterinarioId, LocalDateTime desde, LocalDateTime hasta);

    boolean existsByVeterinarioIdAndInicio(Long veterinarioId, LocalDateTime inicio);
}
