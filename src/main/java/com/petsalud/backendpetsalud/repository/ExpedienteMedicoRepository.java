package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface ExpedienteMedicoRepository extends JpaRepository<ExpedienteMedico, Long> {
    List<ExpedienteMedico> findByMascotaIdOrderByFechaDescIdDesc(Long mascotaId);

    @Query("""
            select distinct e.mascota.id from ExpedienteMedico e
            where e.mascota is not null and (
                e.fechaProximoControl between :desde and :hasta
                or e.fechaProximaVacuna between :desde and :hasta
                or e.fechaProximaDesparasitacion between :desde and :hasta)
            order by e.mascota.id
            """)
    List<Long> buscarMascotasConSeguimiento(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
