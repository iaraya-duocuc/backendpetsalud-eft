package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.HorarioVeterinario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HorarioVeterinarioRepository extends JpaRepository<HorarioVeterinario, Long> {

    List<HorarioVeterinario> findBySucursalIdAndVeterinarioIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(
            Long sucursalId, Long veterinarioId, LocalDateTime desde, LocalDateTime hasta);

    Optional<HorarioVeterinario> findByVeterinarioIdAndInicio(Long veterinarioId, LocalDateTime inicio);

    boolean existsByVeterinarioIdAndInicio(Long veterinarioId, LocalDateTime inicio);
}
