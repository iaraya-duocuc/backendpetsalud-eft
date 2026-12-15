package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.security.UsuarioDetails;

import java.util.List;

public interface ExpedienteMedicoService {
    ExpedienteMedico agregarRegistro(Long mascotaId, Long veterinarioId, ExpedienteMedico datos, UsuarioDetails actor);
    ExpedienteMedico obtenerRegistroPorId(Long id, UsuarioDetails actor);
    List<ExpedienteMedico> listarRegistrosPorMascota(Long mascotaId, UsuarioDetails actor);
    ExpedienteMedico actualizarRegistro(Long id, ExpedienteMedico datos, UsuarioDetails actor);
    void eliminarRegistro(Long id);
}
