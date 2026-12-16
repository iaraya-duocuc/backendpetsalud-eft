package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.CitaService;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/citas")
public class CitaController {

    @Autowired
    private CitaService citaService;

    @GetMapping("/csrf")
    public CsrfToken obtenerCsrf(@Parameter(hidden = true) CsrfToken csrf) {
        return csrf;
    }

    @PostMapping
    public ResponseEntity<Cita> agendarCita(
            @RequestParam Long mascotaId,
            @RequestParam Long veterinarioId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaHora,
            @RequestParam String motivo) {
        Cita nuevaCita = citaService.agendarCita(mascotaId, veterinarioId, sucursalId, fechaHora, motivo);
        return ResponseEntity.ok(nuevaCita);
    }

    @GetMapping(value = "/{id}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<Cita>> obtenerCitaPorId(@PathVariable Long id,
                                                               @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        return citaService.obtenerCitaPorId(id)
                .map(cita -> ResponseEntity.ok(conEnlaces(cita, actor)))
                .orElse(ResponseEntity.notFound().build());
    }

    private EntityModel<Cita> conEnlaces(Cita cita, UsuarioDetails actor) {
        var modelo = EntityModel.of(cita,
                linkTo(methodOn(CitaController.class).obtenerCitaPorId(cita.getId(), null)).withSelfRel());
        if (cita.getMascota() != null && puedeConsultarExpedientes(cita, actor)) {
            modelo.add(linkTo(methodOn(ExpedienteMedicoController.class)
                    .listarRegistrosPorMascota(cita.getMascota().getId(), null)).withRel("expedientes"));
        }
        if (cita.getSucursal() != null && cita.getVeterinario() != null && cita.getFechaHora() != null) {
            modelo.add(linkTo(methodOn(SucursalController.class).consultarDisponibilidad(cita.getSucursal().getId(),
                    cita.getVeterinario().getId(), cita.getFechaHora().toLocalDate())).withRel("disponibilidad"));
        }
        return modelo;
    }

    private boolean puedeConsultarExpedientes(Cita cita, UsuarioDetails actor) {
        var propietario = cita.getMascota().getPropietario();
        return actor != null && (actor.getRol() == Rol.ADMIN || actor.getRol() == Rol.VETERINARIO
                || (propietario != null && actor.getId().equals(propietario.getId())));
    }

    @PutMapping("/{id}/estado")
    public ResponseEntity<Cita> actualizarEstadoCita(@PathVariable Long id, @RequestParam String estado) {
        Cita citaActualizada = citaService.actualizarEstadoCita(id, estado);
        return ResponseEntity.ok(citaActualizada);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelarCita(@PathVariable Long id) {
        citaService.cancelarCita(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mascota/{mascotaId}")
    public ResponseEntity<List<Cita>> listarCitasPorMascota(@PathVariable Long mascotaId) {
        List<Cita> citas = citaService.listarCitasPorMascota(mascotaId);
        return ResponseEntity.ok(citas);
    }

    @GetMapping("/veterinario/{veterinarioId}")
    public ResponseEntity<List<Cita>> listarCitasPorVeterinario(@PathVariable Long veterinarioId) {
        List<Cita> citas = citaService.listarCitasPorVeterinario(veterinarioId);
        return ResponseEntity.ok(citas);
    }

    @GetMapping("/entre-fechas")
    public ResponseEntity<List<Cita>> listarCitasEntreFechas(
            @RequestParam String inicio,
            @RequestParam String fin) {
        LocalDateTime inicioParsed = LocalDateTime.parse(inicio);
        LocalDateTime finParsed = LocalDateTime.parse(fin);
        List<Cita> citas = citaService.listarCitasEntreFechas(inicioParsed, finParsed);
        return ResponseEntity.ok(citas);
    }
}
