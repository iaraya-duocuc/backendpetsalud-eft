package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.service.StockSucursalService;
import com.petsalud.backendpetsalud.service.StockSucursalService.Existencia;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/sucursales/{sucursalId}/stock")
public class StockSucursalController {

    private final StockSucursalService stock;

    public StockSucursalController(StockSucursalService stock) {
        this.stock = stock;
    }

    @GetMapping
    public List<Existencia> listar(@PathVariable Long sucursalId,
                                  @RequestParam(required = false) Integer cantidad) {
        return stock.listar(sucursalId, cantidad);
    }

    @GetMapping(value = "/{productoId}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<Existencia> consultar(@PathVariable Long sucursalId, @PathVariable Long productoId) {
        return EntityModel.of(stock.consultar(sucursalId, productoId),
                linkTo(methodOn(StockSucursalController.class).consultar(sucursalId, productoId)).withSelfRel(),
                linkTo(methodOn(StockSucursalController.class).listar(sucursalId, null)).withRel("inventario"),
                linkTo(methodOn(ProductoController.class).obtenerProductoPorId(productoId)).withRel("producto"));
    }

    @PutMapping("/{productoId}")
    public Existencia fijarCantidad(@PathVariable Long sucursalId, @PathVariable Long productoId,
                                    @RequestBody AjusteStock ajuste) {
        Integer cantidad;
        try {
            cantidad = ajuste.cantidad() == null ? null : ajuste.cantidad().intValueExact();
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La cantidad debe ser un número entero");
        }
        return stock.fijarCantidad(sucursalId, productoId, cantidad);
    }

    public record AjusteStock(BigDecimal cantidad) {}
}
