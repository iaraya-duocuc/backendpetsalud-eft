package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.service.VentaService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/ventas")
public class VentaController {

    @Autowired
    private VentaService ventaService;

    @PostMapping
    public ResponseEntity<Venta> realizarVenta(
            @RequestParam Long usuarioId,
            @RequestParam Long sucursalId,
            @RequestParam(name = "servicioId", defaultValue = "") List<Long> serviciosIds,
            @RequestBody List<Long> productosIds) {
        Venta nuevaVenta = ventaService.realizarVenta(usuarioId, sucursalId, productosIds, serviciosIds);
        return ResponseEntity.ok(nuevaVenta);
    }

    @GetMapping(value = "/{id}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<Venta>> obtenerVentaPorId(@PathVariable Long id) {
        return ventaService.obtenerVentaPorId(id)
                .map(venta -> ResponseEntity.ok(conEnlaces(venta)))
                .orElse(ResponseEntity.notFound().build());
    }

    private EntityModel<Venta> conEnlaces(Venta venta) {
        var modelo = EntityModel.of(venta,
                linkTo(methodOn(VentaController.class).obtenerVentaPorId(venta.getId())).withSelfRel());
        if (venta.getSucursal() != null) {
            modelo.add(linkTo(methodOn(StockSucursalController.class)
                    .listar(venta.getSucursal().getId(), null)).withRel("stock-sucursal"));
        }
        if (venta.getUsuario() != null) {
            modelo.add(linkTo(methodOn(VentaController.class).listarVentasPorUsuario(venta.getUsuario().getId()))
                    .withRel("ventas-usuario"));
        }
        return modelo;
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<Venta>> listarVentasPorUsuario(@PathVariable Long usuarioId) {
        List<Venta> ventas = ventaService.listarVentasPorUsuario(usuarioId);
        return ResponseEntity.ok(ventas);
    }

    @GetMapping
    public ResponseEntity<List<Venta>> listarTodasLasVentas() {
        List<Venta> ventas = ventaService.listarTodasLasVentas();
        return ResponseEntity.ok(ventas);
    }
}
