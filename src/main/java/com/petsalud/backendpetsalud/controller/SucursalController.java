package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.service.AgendaVeterinariaService;
import com.petsalud.backendpetsalud.service.AgendaVeterinariaService.Bloque;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/sucursales")
public class SucursalController {

    private final AgendaVeterinariaService agenda;

    public SucursalController(AgendaVeterinariaService agenda) {
        this.agenda = agenda;
    }

    @GetMapping
    public List<Sucursal> listarSucursales() {
        return agenda.listarSucursales();
    }

    @GetMapping("/csrf")
    public CsrfToken obtenerCsrf(@Parameter(hidden = true) CsrfToken csrf) {
        return csrf;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Sucursal crearSucursal(@RequestBody NuevaSucursal solicitud) {
        return agenda.crearSucursal(solicitud.nombre(), solicitud.direccion(), solicitud.comuna(), solicitud.region());
    }

    @PostMapping("/{sucursalId}/disponibilidad")
    @ResponseStatus(HttpStatus.CREATED)
    public Bloque habilitarHorario(@PathVariable Long sucursalId, @RequestBody NuevoHorario solicitud) {
        return agenda.habilitarHorario(sucursalId, solicitud.veterinarioId(), solicitud.inicio());
    }

    @GetMapping("/{sucursalId}/disponibilidad")
    public List<Bloque> consultarDisponibilidad(
            @PathVariable Long sucursalId, @RequestParam Long veterinarioId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return agenda.consultarDisponibilidad(sucursalId, veterinarioId, fecha);
    }

    public record NuevaSucursal(String nombre, String direccion, String comuna, String region) {}
    public record NuevoHorario(Long veterinarioId, LocalDateTime inicio) {}
}
