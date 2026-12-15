package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.ExpedienteMedicoService;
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
                                           @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.agregarRegistro(mascotaId, veterinarioId, datos, actor);
    }

    @GetMapping("/{id}")
    public ExpedienteMedico obtenerRegistroPorId(@PathVariable Long id, @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.obtenerRegistroPorId(id, actor);
    }

    @GetMapping("/mascota/{mascotaId}")
    public List<ExpedienteMedico> listarRegistrosPorMascota(@PathVariable Long mascotaId,
                                                         @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.listarRegistrosPorMascota(mascotaId, actor);
    }

    @PutMapping("/{id}")
    public ExpedienteMedico actualizarRegistro(@PathVariable Long id, @RequestBody ExpedienteMedico datos,
                                              @AuthenticationPrincipal UsuarioDetails actor) {
        return expedientes.actualizarRegistro(id, datos, actor);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarRegistro(@PathVariable Long id) {
        expedientes.eliminarRegistro(id);
    }
}
