package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.NotificacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {

    @Autowired
    private NotificacionService notificacionService;

    @PostMapping("/usuario/{usuarioId}")
    public ResponseEntity<Notificacion> enviarNotificacion(@PathVariable Long usuarioId, @RequestBody Aviso aviso) {
        return ResponseEntity.ok(notificacionService.enviarNotificacion(usuarioId, aviso.tipo(), aviso.mensaje()));
    }

    @PostMapping("/clientes")
    @ResponseStatus(HttpStatus.CREATED)
    public Publicacion publicarParaClientes(@RequestBody Aviso aviso) {
        return new Publicacion(notificacionService.publicarParaClientes(aviso.tipo(), aviso.mensaje()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Notificacion> obtenerNotificacionPorId(@PathVariable Long id,
                                                                  @AuthenticationPrincipal UsuarioDetails actor) {
        return notificacionService.obtenerNotificacionPorId(id).map(notificacion -> {
            verificarDestinatario(notificacion, actor);
            return ResponseEntity.ok(notificacion);
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<Notificacion>> listarNotificacionesPorUsuario(@PathVariable Long usuarioId,
                                                                             @AuthenticationPrincipal UsuarioDetails actor) {
        verificarAcceso(usuarioId, actor);
        List<Notificacion> notificaciones = notificacionService.listarNotificacionesPorUsuario(usuarioId);
        return ResponseEntity.ok(notificaciones);
    }

    @GetMapping("/usuario/{usuarioId}/no-leidas")
    public ResponseEntity<List<Notificacion>> listarNotificacionesNoLeidas(@PathVariable Long usuarioId,
                                                                           @AuthenticationPrincipal UsuarioDetails actor) {
        verificarAcceso(usuarioId, actor);
        List<Notificacion> notificaciones = notificacionService.listarNotificacionesNoLeidas(usuarioId);
        return ResponseEntity.ok(notificaciones);
    }

    @PutMapping("/{id}/leida")
    public ResponseEntity<Void> marcarComoLeida(@PathVariable Long id, @AuthenticationPrincipal UsuarioDetails actor) {
        notificacionService.obtenerNotificacionPorId(id).ifPresent(notificacion -> {
            verificarDestinatario(notificacion, actor);
            notificacionService.marcarComoLeida(id);
        });
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarNotificacion(@PathVariable Long id, @AuthenticationPrincipal UsuarioDetails actor) {
        notificacionService.obtenerNotificacionPorId(id).ifPresent(notificacion -> {
            verificarDestinatario(notificacion, actor);
            notificacionService.eliminarNotificacion(id);
        });
        return ResponseEntity.noContent().build();
    }

    public record Aviso(String tipo, String mensaje) {}
    public record Publicacion(int destinatarios) {}

    private void verificarDestinatario(Notificacion notificacion, UsuarioDetails actor) {
        verificarAcceso(notificacion.getUsuario() == null ? null : notificacion.getUsuario().getId(), actor);
    }

    private void verificarAcceso(Long usuarioId, UsuarioDetails actor) {
        if (actor == null || (actor.getRol() != Rol.ADMIN && !actor.getId().equals(usuarioId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sin acceso a las notificaciones");
        }
    }
}
