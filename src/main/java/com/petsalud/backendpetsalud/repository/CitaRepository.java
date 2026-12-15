package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Cita;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CitaRepository extends JpaRepository<Cita, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cita c where c.id = :id")
    Optional<Cita> buscarParaActualizar(@Param("id") Long id);

    @Query("""
            select count(c) > 0 from Cita c
            where (c.veterinario.id = :veterinarioId or c.mascota.id = :mascotaId)
              and c.fechaHora > :desde and c.fechaHora < :hasta
              and (c.estado is null or lower(trim(c.estado)) <> 'cancelada')
              and (:citaExcluida is null or c.id <> :citaExcluida)
            """)
    boolean hayCitaOcupada(@Param("veterinarioId") Long veterinarioId, @Param("mascotaId") Long mascotaId,
                           @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                           @Param("citaExcluida") Long citaExcluida);

    List<Cita> findByMascotaId(Long mascotaId);
    List<Cita> findByVeterinarioId(Long veterinarioId);
    List<Cita> findByFechaHoraBetween(LocalDateTime inicio, LocalDateTime fin);
    List<Cita> findByVeterinarioIdAndFechaHoraGreaterThanAndFechaHoraLessThan(
            Long veterinarioId, LocalDateTime desde, LocalDateTime hasta);
}
