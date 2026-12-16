package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.ExpedienteMedicoService;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/expedientes")
public class ExpedienteMedicoController {

    private final ExpedienteMedicoService expedientes;

    public ExpedienteMedicoController(ExpedienteMedicoService expedientes) {
        this.expedientes = expedientes;
    }

    @PostMapping
    public ExpedienteMedico agregarRegistro(@RequestParam Long mascotaId, @RequestParam Long veterinarioId,
                                           @RequestBody ExpedienteMedico datos,
                                           @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.agregarRegistro(mascotaId, veterinarioId, datos, actor);
    }

    @GetMapping(value = "/{id}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<ExpedienteMedico> obtenerRegistroPorId(@PathVariable Long id,
                                                              @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        ExpedienteMedico registro = expedientes.obtenerRegistroPorId(id, actor);
        var modelo = EntityModel.of(registro,
                linkTo(methodOn(ExpedienteMedicoController.class).obtenerRegistroPorId(id, null)).withSelfRel());
        if (registro.getMascota() != null) {
            modelo.add(linkTo(methodOn(ExpedienteMedicoController.class)
                    .listarRegistrosPorMascota(registro.getMascota().getId(), null)).withRel("historial"));
        }
        return modelo;
    }

    @GetMapping("/mascota/{mascotaId}")
    public List<ExpedienteMedico> listarRegistrosPorMascota(@PathVariable Long mascotaId,
                                                         @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.listarRegistrosPorMascota(mascotaId, actor);
    }

    @PutMapping("/{id}")
    public ExpedienteMedico actualizarRegistro(@PathVariable Long id, @RequestBody ExpedienteMedico datos,
                                              @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.actualizarRegistro(id, datos, actor);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarRegistro(@PathVariable Long id) {
        expedientes.eliminarRegistro(id);
    }
}
