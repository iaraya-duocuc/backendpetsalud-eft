package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Recompensa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecompensaRepository extends JpaRepository<Recompensa, Long> {
    List<Recompensa> findByUsuarioId(Long usuarioId);

    boolean existsByVentaId(Long ventaId);

    @Query("select coalesce(sum(r.puntos), 0) from Recompensa r where r.usuario.id = :usuarioId")
    long saldoPorUsuario(@Param("usuarioId") Long usuarioId);
}
