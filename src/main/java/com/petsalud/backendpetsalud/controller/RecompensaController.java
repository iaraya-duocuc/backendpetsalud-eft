package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.RecompensaService;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/recompensas")
public class RecompensaController {

    private final RecompensaService recompensas;

    public RecompensaController(RecompensaService recompensas) {
        this.recompensas = recompensas;
    }

    @PostMapping("/usuario/{usuarioId}")
    public ResponseEntity<Recompensa> agregarRecompensa(@PathVariable Long usuarioId, @RequestBody Recompensa datos) {
        return ResponseEntity.ok(recompensas.agregarRecompensa(usuarioId, datos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Recompensa> obtenerRecompensaPorId(@PathVariable Long id,
                                                             @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        return recompensas.obtenerRecompensaPorId(id).map(recompensa -> {
            verificarAcceso(recompensa.getUsuario() == null ? null : recompensa.getUsuario().getId(), actor);
            return ResponseEntity.ok(recompensa);
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/usuario/{usuarioId}")
    public List<Recompensa> listarRecompensasPorUsuario(@PathVariable Long usuarioId,
                                                       @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        verificarAcceso(usuarioId, actor);
        return recompensas.listarRecompensasPorUsuario(usuarioId);
    }

    @GetMapping("/usuario/{usuarioId}/saldo")
    public Saldo consultarSaldo(@PathVariable Long usuarioId, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        verificarAcceso(usuarioId, actor);
        return new Saldo(usuarioId, recompensas.consultarSaldo(usuarioId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarRecompensa(@PathVariable Long id) {
        recompensas.eliminarRecompensa(id);
        return ResponseEntity.noContent().build();
    }

    private void verificarAcceso(Long usuarioId, UsuarioDetails actor) {
        if (actor == null || (actor.getRol() != Rol.ADMIN && !actor.getId().equals(usuarioId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sin acceso a las recompensas del usuario");
        }
    }

    public record Saldo(Long usuarioId, long puntos) {}
}
