package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.controller.ReposicionController.Configuracion;
import com.petsalud.backendpetsalud.controller.ReposicionController.NuevoProveedor;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.PedidoProveedorRepository;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reposicion",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class ReposicionTests {

    private static final String STOCK = "/api/sucursales/{sucursalId}/stock/{productoId}";
    private static final String PEDIDOS = "/api/sucursales/{sucursalId}/pedidos-proveedor";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private SucursalRepository sucursales;
    @Autowired private ProductoRepository productos;
    @Autowired private StockSucursalRepository stock;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PedidoProveedorRepository pedidos;
    @Autowired private VentaService ventas;
    @Autowired private JdbcTemplate jdbc;

    private Sucursal santiago;
    private Sucursal valparaiso;
    private Producto producto;
    private Usuario cliente;

    @BeforeEach
    void prepararInventario() {
        santiago = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        valparaiso = sucursales.save(new Sucursal("Valparaíso", "Calle 2", "Valparaíso", "Valparaíso"));
        producto = productos.save(Producto.builder().nombre("Alimento").precio(new BigDecimal("5500")).build());
        cliente = usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password("solo-fixture").rol(Rol.CLIENTE).build());
        stock.save(new StockSucursal(santiago, producto, 5));
        stock.save(new StockSucursal(valparaiso, producto, 5));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void ventasConcurrentesBajoElUmbralGeneranUnPedidoPorSucursal() throws Exception {
        long proveedorId = crearProveedor();
        mvc.perform(configurar(santiago, proveedorId, 5)).andExpect(status().isOk());
        mvc.perform(configurar(valparaiso, proveedorId, 5)).andExpect(status().isOk());
        mvc.perform(get(PEDIDOS, santiago.getId())).andExpect(jsonPath("$.length()").value(0));

        var salida = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primera = executor.submit(() -> vender(santiago, salida));
            var segunda = executor.submit(() -> vender(santiago, salida));
            assertThat(primera.get(10, TimeUnit.SECONDS)).isEqualTo(200);
            assertThat(segunda.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            executor.shutdownNow();
        }
        mvc.perform(get(PEDIDOS, santiago.getId()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].proveedorId").value((int) proveedorId))
                .andExpect(jsonPath("$[0].cantidad").value(10))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"));
        mvc.perform(get(PEDIDOS, valparaiso.getId())).andExpect(jsonPath("$.length()").value(0));
        assertThat(cantidad(santiago)).isEqualTo(3);
        assertThat(cantidad(valparaiso)).isEqualTo(5);
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void configuracionYRecepcionRespetanEstadoYCantidadDelPedido() throws Exception {
        long proveedorId = crearProveedor();
        mvc.perform(configurar(santiago, proveedorId, 6)).andExpect(status().isOk());
        var pedido = pedidos.findByStockSucursalIdOrderByIdDesc(santiago.getId()).get(0);

        mvc.perform(ajustar(santiago, 3)).andExpect(status().isOk());
        mvc.perform(put(PEDIDOS + "/{id}/recepcion", valparaiso.getId(), pedido.getId()).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(put(PEDIDOS + "/{id}/recepcion", santiago.getId(), pedido.getId()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECIBIDO"));
        mvc.perform(put(PEDIDOS + "/{id}/recepcion", santiago.getId(), pedido.getId()).with(csrf()))
                .andExpect(status().isOk());
        assertThat(cantidad(santiago)).isEqualTo(13);

        mvc.perform(ajustar(santiago, 4)).andExpect(status().isOk());
        mvc.perform(get(PEDIDOS, santiago.getId()))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$[1].estado").value("RECIBIDO"));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void unFalloAlGuardarLaVentaRevierteElPedidoAutomatico() throws Exception {
        mvc.perform(configurar(santiago, crearProveedor(), 5)).andExpect(status().isOk());
        jdbc.execute("alter table venta_productos add constraint ck_reposicion_prueba check (producto_id <> "
                + producto.getId() + ")");
        try {
            assertThatThrownBy(() -> ventas.realizarVenta(cliente.getId(), santiago.getId(), List.of(producto.getId()), List.of()))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbc.execute("alter table venta_productos drop constraint ck_reposicion_prueba");
        }
        assertThat(cantidad(santiago)).isEqualTo(5);
        assertThat(pedidos.findByStockSucursalIdOrderByIdDesc(santiago.getId())).isEmpty();
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void configuracionYPedidosSonAdministrativos() throws Exception {
        mvc.perform(configurar(santiago, 1, 5)).andExpect(status().isForbidden());
        mvc.perform(get(PEDIDOS, santiago.getId())).andExpect(status().isForbidden());
        mvc.perform(put(PEDIDOS + "/{id}/recepcion", santiago.getId(), 1).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/proveedores")).andExpect(status().isForbidden());
    }

    private long crearProveedor() throws Exception {
        var respuesta = mvc.perform(post("/api/proveedores").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new NuevoProveedor("Distribuidora veterinaria"))))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return json.readTree(respuesta.getContentAsString()).get("id").asLong();
    }

    private MockHttpServletRequestBuilder configurar(Sucursal sucursal, long proveedorId, int umbral) throws Exception {
        return put(STOCK + "/reposicion", sucursal.getId(), producto.getId()).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new Configuracion(proveedorId, BigDecimal.valueOf(umbral), BigDecimal.TEN)));
    }

    private MockHttpServletRequestBuilder ajustar(Sucursal sucursal, int cantidad) {
        return put(STOCK, sucursal.getId(), producto.getId()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"cantidad\":" + cantidad + "}");
    }

    private int vender(Sucursal sucursal, CyclicBarrier salida) throws Exception {
        salida.await(5, TimeUnit.SECONDS);
        return mvc.perform(post("/api/ventas").with(csrf()).with(user("cliente"))
                        .param("sucursalId", sucursal.getId().toString()).param("usuarioId", cliente.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(List.of(producto.getId()))))
                .andReturn().getResponse().getStatus();
    }

    private int cantidad(Sucursal sucursal) {
        return stock.findBySucursalIdAndProductoId(sucursal.getId(), producto.getId()).orElseThrow().getCantidad();
    }
}
