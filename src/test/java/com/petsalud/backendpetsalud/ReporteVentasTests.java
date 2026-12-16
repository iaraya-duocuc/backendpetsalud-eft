package com.petsalud.backendpetsalud;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.ServicioClinica;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.ServicioClinicaRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reportes",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class ReporteVentasTests {

    private static final LocalDate DESDE = LocalDate.of(2026, 11, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 11, 3);

    @Autowired private MockMvc mvc;
    @Autowired private VentaRepository ventas;
    @Autowired private ProductoRepository productos;
    @Autowired private ServicioClinicaRepository servicios;
    @Autowired private StockSucursalRepository stocks;
    @Autowired private SucursalRepository sucursales;
    @Autowired private UsuarioRepository usuarios;

    private Sucursal santiago;
    private Sucursal valparaiso;
    private Producto alimento;
    private Producto medicamento;
    private ServicioClinica consulta;
    private ServicioClinica peluqueria;
    private Usuario cliente;

    @BeforeEach
    void prepararCatalogo() {
        santiago = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        valparaiso = sucursales.save(new Sucursal("Valparaíso", "Calle 2", "Valparaíso", "Valparaíso"));
        alimento = productos.save(Producto.builder().nombre("Alimento").precio(new BigDecimal("1000")).build());
        medicamento = productos.save(Producto.builder().nombre("Medicamento").precio(new BigDecimal("1500")).build());
        consulta = servicios.save(new ServicioClinica("Consulta", new BigDecimal("5000")));
        peluqueria = servicios.save(new ServicioClinica("Peluquería", new BigDecimal("3000")));
        cliente = usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password("solo-fixture").rol(Rol.CLIENTE).build());
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void calculaDemandaYComprasDiariasPorSucursalSinDuplicarMontos() throws Exception {
        guardar(santiago, DESDE.atStartOfDay(), 11_500, List.of(alimento, alimento, medicamento),
                List.of(consulta, peluqueria));
        guardar(santiago, DESDE.atTime(12, 0), 1_000, List.of(alimento), List.of());
        guardar(santiago, HASTA.atTime(23, 59), 10_000, List.of(), List.of(consulta, consulta));
        guardar(santiago, DESDE.minusDays(1).atTime(23, 59), 3_000, List.of(), List.of(peluqueria));
        guardar(santiago, HASTA.plusDays(1).atStartOfDay(), 5_000, List.of(), List.of(consulta));
        guardar(valparaiso, DESDE.atTime(10, 0), 3_000, List.of(), List.of(peluqueria));
        guardar(null, DESDE.atTime(11, 0), 1_500, List.of(medicamento), List.of());

        mvc.perform(reporte(santiago.getId(), DESDE, HASTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos.length()").value(2))
                .andExpect(jsonPath("$.productos[0].nombre").value("Alimento"))
                .andExpect(jsonPath("$.productos[0].unidades").value(3))
                .andExpect(jsonPath("$.productos[1].unidades").value(1))
                .andExpect(jsonPath("$.servicios.length()").value(2))
                .andExpect(jsonPath("$.servicios[0].nombre").value("Consulta"))
                .andExpect(jsonPath("$.servicios[0].unidades").value(3))
                .andExpect(jsonPath("$.servicios[1].unidades").value(1))
                .andExpect(jsonPath("$.tendenciaDiaria.length()").value(2))
                .andExpect(jsonPath("$.tendenciaDiaria[0].fecha").value(DESDE.toString()))
                .andExpect(jsonPath("$.tendenciaDiaria[0].compras").value(2))
                .andExpect(jsonPath("$.tendenciaDiaria[0].monto").value(12500))
                .andExpect(jsonPath("$.tendenciaDiaria[1].fecha").value(HASTA.toString()))
                .andExpect(jsonPath("$.tendenciaDiaria[1].compras").value(1));
        mvc.perform(reporte(valparaiso.getId(), DESDE, HASTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos.length()").value(0))
                .andExpect(jsonPath("$.servicios[0].nombre").value("Peluquería"))
                .andExpect(jsonPath("$.tendenciaDiaria[0].monto").value(3000));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void registraServiciosEnVentasMixtasYVentasSinProductos() throws Exception {
        stocks.save(new StockSucursal(santiago, alimento, 3));
        LocalDate hoy = LocalDate.now();

        mvc.perform(compra("[" + alimento.getId() + "]")
                        .param("servicioId", consulta.getId().toString(), consulta.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicios.length()").value(2))
                .andExpect(jsonPath("$.total").value(11000));
        mvc.perform(compra("[]").param("servicioId", peluqueria.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3000));
        mvc.perform(compra("[" + alimento.getId() + "]").param("servicioId", Long.toString(Long.MAX_VALUE)))
                .andExpect(status().isNotFound());

        assertThat(stocks.findBySucursalIdAndProductoId(santiago.getId(), alimento.getId())
                .orElseThrow().getCantidad()).isEqualTo(2);
        mvc.perform(reporte(santiago.getId(), hoy, hoy.plusDays(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[0].unidades").value(1))
                .andExpect(jsonPath("$.servicios[0].unidades").value(2));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void validaPeriodoSucursalYPrecioDelServicio() throws Exception {
        mvc.perform(reporte(santiago.getId(), HASTA, DESDE)).andExpect(status().isBadRequest());
        mvc.perform(reporte(Long.MAX_VALUE, DESDE, HASTA)).andExpect(status().isNotFound());
        mvc.perform(reporte(santiago.getId(), DESDE, HASTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos.length()").value(0))
                .andExpect(jsonPath("$.servicios.length()").value(0))
                .andExpect(jsonPath("$.tendenciaDiaria.length()").value(0));
        mvc.perform(post("/api/servicios").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Baño\",\"precio\":8000.001}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/servicios").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Baño\",\"precio\":8000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Baño"));
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void restringeElReporteYLaCreacionDeServiciosAlAdministrador() throws Exception {
        mvc.perform(reporte(santiago.getId(), DESDE, HASTA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/servicios")).andExpect(status().isOk());
        mvc.perform(post("/api/servicios").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Baño\",\"precio\":8000}"))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder reporte(Long sucursalId, LocalDate desde, LocalDate hasta) {
        return get("/api/reportes/ventas").param("sucursalId", sucursalId.toString())
                .param("desde", desde.toString()).param("hasta", hasta.toString());
    }

    private MockHttpServletRequestBuilder compra(String body) {
        return post("/api/ventas").with(csrf()).param("usuarioId", cliente.getId().toString())
                .param("sucursalId", santiago.getId().toString()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private void guardar(Sucursal sucursal, LocalDateTime fecha, int total, List<Producto> articulos,
                         List<ServicioClinica> serviciosVendidos) {
        ventas.save(Venta.builder().usuario(cliente).sucursal(sucursal).fecha(fecha).total(BigDecimal.valueOf(total))
                .productos(articulos).servicios(serviciosVendidos).build());
    }
}
