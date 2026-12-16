package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import com.petsalud.backendpetsalud.service.VentaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ventas",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class VentaSucursalTests {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private VentaService ventaService;
    @Autowired private VentaRepository ventas;
    @Autowired private ProductoRepository productos;
    @Autowired private StockSucursalRepository stock;
    @Autowired private SucursalRepository sucursales;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private JdbcTemplate jdbc;

    private Sucursal santiago;
    private Sucursal valparaiso;
    private Producto alimento;
    private Producto medicamento;
    private Usuario cliente;

    @BeforeEach
    void prepararInventario() {
        santiago = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        valparaiso = sucursales.save(new Sucursal("Valparaíso", "Calle 2", "Valparaíso", "Valparaíso"));
        alimento = productos.save(Producto.builder().nombre("Alimento").precio(new BigDecimal("5500")).stock(30).build());
        medicamento = productos.save(Producto.builder().nombre("Medicamento").precio(new BigDecimal("3900")).build());
        cliente = usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password("solo-fixture").rol(Rol.CLIENTE).build());
    }

    @Test
    @WithMockUser
    void guardaVentaConVariasUnidadesYDescuentaSoloLaSucursalElegida() throws Exception {
        stock.save(new StockSucursal(santiago, alimento, 5));
        stock.save(new StockSucursal(santiago, medicamento, 2));
        stock.save(new StockSucursal(valparaiso, alimento, 10));

        var respuesta = mvc.perform(compra(santiago, List.of(alimento.getId(), alimento.getId(), medicamento.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(14900))
                .andExpect(jsonPath("$.sucursal.id").value(santiago.getId().intValue()))
                .andExpect(jsonPath("$.usuario.password").doesNotExist())
                .andReturn().getResponse();
        long id = json.readTree(respuesta.getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/ventas/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos.length()").value(3))
                .andExpect(jsonPath("$.total").value(14900));

        assertThat(cantidad(santiago, alimento)).isEqualTo(3);
        assertThat(cantidad(santiago, medicamento)).isEqualTo(1);
        assertThat(cantidad(valparaiso, alimento)).isEqualTo(10);
        assertThat(productos.findById(alimento.getId()).orElseThrow().getStock()).isEqualTo(30);
    }

    @Test
    @WithMockUser
    void unaCompraSinStockLocalNoPersisteVentaNiDescuentaOtrosProductos() throws Exception {
        stock.save(new StockSucursal(santiago, alimento, 3));
        stock.save(new StockSucursal(valparaiso, medicamento, 10));
        mvc.perform(compra(santiago, List.of(alimento.getId(), medicamento.getId())))
                .andExpect(status().isConflict());
        mvc.perform(compra(santiago, List.of()))
                .andExpect(status().isBadRequest());
        mvc.perform(compra(santiago, List.of(alimento.getId(), Long.MAX_VALUE)))
                .andExpect(status().isNotFound());
        assertThat(ventas.findByUsuarioId(cliente.getId())).isEmpty();
        assertThat(cantidad(santiago, alimento)).isEqualTo(3);
        assertThat(cantidad(valparaiso, medicamento)).isEqualTo(10);
    }

    @Test
    void revierteElDescuentoSiLaBaseRechazaElDetalleDeVenta() {
        stock.save(new StockSucursal(santiago, alimento, 3));
        jdbc.execute("alter table venta_productos add constraint ck_rechazo_detalle_prueba check (producto_id <> "
                + alimento.getId() + ")");
        try {
            assertThatThrownBy(() -> ventaService.realizarVenta(cliente.getId(), santiago.getId(), List.of(alimento.getId()), List.of()))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbc.execute("alter table venta_productos drop constraint ck_rechazo_detalle_prueba");
        }
        assertThat(ventas.findByUsuarioId(cliente.getId())).isEmpty();
        assertThat(cantidad(santiago, alimento)).isEqualTo(3);
    }

    @Test
    void dosComprasSimultaneasNoPuedenVenderLaUltimaUnidad() throws Exception {
        stock.save(new StockSucursal(santiago, alimento, 1));
        var salida = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primera = executor.submit(() -> compraConcurrente(salida));
            var segunda = executor.submit(() -> compraConcurrente(salida));
            assertThat(List.of(primera.get(10, TimeUnit.SECONDS), segunda.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        } finally {
            executor.shutdownNow();
        }
        assertThat(ventas.findByUsuarioId(cliente.getId())).hasSize(1);
        assertThat(cantidad(santiago, alimento)).isZero();
    }

    @Test
    @WithMockUser
    void permiteConsultarUnaVentaHistoricaSinSucursal() throws Exception {
        Venta historica = ventas.save(Venta.builder().usuario(cliente).total(BigDecimal.ZERO).productos(List.of()).build());
        mvc.perform(get("/api/ventas/{id}", historica.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sucursal").doesNotExist());
    }

    private int compraConcurrente(CyclicBarrier salida) throws Exception {
        salida.await(5, TimeUnit.SECONDS);
        return mvc.perform(compra(santiago, List.of(alimento.getId())).with(user("cliente")))
                .andReturn().getResponse().getStatus();
    }

    private MockHttpServletRequestBuilder compra(Sucursal sucursal, List<Long> ids) throws Exception {
        return post("/api/ventas").with(csrf())
                .param("usuarioId", cliente.getId().toString()).param("sucursalId", sucursal.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(ids));
    }

    private int cantidad(Sucursal sucursal, Producto producto) {
        return stock.findBySucursalIdAndProductoId(sucursal.getId(), producto.getId()).orElseThrow().getCantidad();
    }
}
