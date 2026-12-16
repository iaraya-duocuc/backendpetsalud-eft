package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.ServicioClinica;
import com.petsalud.backendpetsalud.repository.ServicioClinicaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@RestController
@RequestMapping("/api/servicios")
public class ServicioClinicaController {

    private static final BigDecimal LIMITE_PRECIO = new BigDecimal("100000000000000000");

    private final ServicioClinicaRepository servicios;

    public ServicioClinicaController(ServicioClinicaRepository servicios) {
        this.servicios = servicios;
    }

    @GetMapping
    public List<ServicioClinica> listar() {
        return servicios.findAllByOrderByNombreAscIdAsc();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServicioClinica crear(@RequestBody NuevoServicio datos) {
        if (datos.nombre() == null || datos.nombre().isBlank() || datos.nombre().strip().length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica un nombre de servicio válido");
        }
        if (datos.precio() == null || datos.precio().signum() < 0
                || datos.precio().stripTrailingZeros().scale() > 2
                || datos.precio().compareTo(LIMITE_PRECIO) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica un precio válido con hasta dos decimales");
        }
        return servicios.save(new ServicioClinica(datos.nombre().strip(),
                datos.precio().setScale(2, RoundingMode.UNNECESSARY)));
    }

    public record NuevoServicio(String nombre, BigDecimal precio) {}
}
