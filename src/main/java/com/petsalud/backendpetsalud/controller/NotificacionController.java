package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.NotificacionService;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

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

    @GetMapping(value = "/{id}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<Notificacion>> obtenerNotificacionPorId(@PathVariable Long id,
                                                                  @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        return notificacionService.obtenerNotificacionPorId(id).map(notificacion -> {
            verificarDestinatario(notificacion, actor);
            var modelo = EntityModel.of(notificacion, linkTo(methodOn(NotificacionController.class)
                    .obtenerNotificacionPorId(id, null)).withSelfRel());
            if (notificacion.getUsuario() != null) {
                modelo.add(linkTo(methodOn(NotificacionController.class).listarNotificacionesPorUsuario(
                        notificacion.getUsuario().getId(), null)).withRel("bandeja"));
            }
            return ResponseEntity.ok(modelo);
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<Notificacion>> listarNotificacionesPorUsuario(@PathVariable Long usuarioId,
                                                                             @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        verificarAcceso(usuarioId, actor);
        List<Notificacion> notificaciones = notificacionService.listarNotificacionesPorUsuario(usuarioId);
        return ResponseEntity.ok(notificaciones);
    }

    @GetMapping("/usuario/{usuarioId}/no-leidas")
    public ResponseEntity<List<Notificacion>> listarNotificacionesNoLeidas(@PathVariable Long usuarioId,
                                                                           @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        verificarAcceso(usuarioId, actor);
        List<Notificacion> notificaciones = notificacionService.listarNotificacionesNoLeidas(usuarioId);
        return ResponseEntity.ok(notificaciones);
    }

    @PutMapping("/{id}/leida")
    public ResponseEntity<Void> marcarComoLeida(@PathVariable Long id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        notificacionService.obtenerNotificacionPorId(id).ifPresent(notificacion -> {
            verificarDestinatario(notificacion, actor);
            notificacionService.marcarComoLeida(id);
        });
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarNotificacion(@PathVariable Long id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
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
