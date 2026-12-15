package com.petsalud.identidad.security;

import com.petsalud.identidad.repository.MascotaRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class Propiedad {

    private final MascotaRepository mascotas;

    public Propiedad(MascotaRepository mascotas) {
        this.mascotas = mascotas;
    }

    public boolean esPerfilPropio(Authentication autenticacion, Long propietarioId) {
        return autenticacion.getPrincipal() instanceof UsuarioDetails usuario
                && usuario.getId().equals(propietarioId);
    }

    public boolean esMascotaPropia(Authentication autenticacion, Long mascotaId) {
        return autenticacion.getPrincipal() instanceof UsuarioDetails usuario
                && mascotas.existsByIdAndPropietarioId(mascotaId, usuario.getId());
    }
}
