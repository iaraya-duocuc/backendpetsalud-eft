package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.ServicioClinica;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.ServicioClinicaRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import com.petsalud.backendpetsalud.service.RecompensaService;
import com.petsalud.backendpetsalud.service.VentaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fidelizacion",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class FidelizacionTests {

    private static final String RECOMPENSAS = "/api/recompensas/usuario/{id}";
    private static final String PASSWORD = "ClaveDePruebaLocal";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ProductoRepository productos;
    @Autowired private ServicioClinicaRepository servicios;
    @Autowired private StockSucursalRepository stock;
    @Autowired private SucursalRepository sucursales;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private VentaRepository ventas;
    @Autowired private RecompensaRepository recompensas;
    @Autowired private RecompensaService fidelizacion;
    @Autowired private VentaService ventaService;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    private Usuario cliente;
    private Sucursal sucursal;
    private Producto producto;

    @BeforeEach
    void prepararVenta() {
        cliente = usuario(Rol.CLIENTE);
        sucursal = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        producto = productos.save(Producto.builder().nombre("Alimento").precio(new BigDecimal("2500")).build());
        stock.save(new StockSucursal(sucursal, producto, 4));
    }

    @Test
    void sumaPuntosPorProductosYServiciosYExponeSaldoEHistorial() throws Exception {
        var servicio = servicios.save(new ServicioClinica("Consulta", new BigDecimal("4200")));
        var respuesta = mvc.perform(post("/api/ventas").with(csrf()).with(httpBasic(cliente.getEmail(), PASSWORD))
                        .param("usuarioId", cliente.getId().toString()).param("sucursalId", sucursal.getId().toString())
                        .param("servicioId", servicio.getId().toString()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(List.of(producto.getId()))))
                .andExpect(status().isOk()).andReturn().getResponse();
        long ventaId = json.readTree(respuesta.getContentAsString()).get("id").asLong();
        ventaService.realizarVenta(cliente.getId(), sucursal.getId(), List.of(), List.of(servicio.getId()));

        mvc.perform(get(RECOMPENSAS + "/saldo", cliente.getId()).with(httpBasic(cliente.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.puntos").value(10));
        mvc.perform(get(RECOMPENSAS, cliente.getId()).with(httpBasic(cliente.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.venta.id == " + ventaId + ")].puntos").value(contains(6)))
                .andExpect(jsonPath("$[0].usuario.password").doesNotExist());

        Recompensa original = recompensas.findByUsuarioId(cliente.getId()).stream()
                .filter(recompensa -> recompensa.getPuntos() == 6).findFirst().orElseThrow();
        mvc.perform(delete("/api/recompensas/{id}", original.getId()).with(csrf())
                        .with(httpBasic(usuario(Rol.ADMIN).getEmail(), PASSWORD)))
                .andExpect(status().isConflict());
    }

    @Test
    void procesarDosVecesLaMismaVentaEnParaleloCreaSoloUnAbono() throws Exception {
        Venta venta = ventas.save(Venta.builder().usuario(cliente).sucursal(sucursal)
                .total(new BigDecimal("4200")).productos(List.of()).servicios(List.of()).build());
        var salida = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primero = executor.submit(() -> abonar(salida, venta.getId()));
            var segundo = executor.submit(() -> abonar(salida, venta.getId()));
            primero.get(10, TimeUnit.SECONDS);
            segundo.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
        assertThat(recompensas.findByUsuarioId(cliente.getId())).hasSize(1);
        assertThat(fidelizacion.consultarSaldo(cliente.getId())).isEqualTo(4);
    }

    @Test
    void ventaFallidaRevierteTantoLosPuntosComoElStock() {
        jdbc.execute("alter table venta_productos add constraint ck_fidelizacion_prueba check (producto_id <> "
                + producto.getId() + ")");
        try {
            assertThatThrownBy(() -> ventaService.realizarVenta(cliente.getId(), sucursal.getId(),
                    List.of(producto.getId()), List.of())).isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbc.execute("alter table venta_productos drop constraint ck_fidelizacion_prueba");
        }
        assertThat(ventas.findByUsuarioId(cliente.getId())).isEmpty();
        assertThat(recompensas.findByUsuarioId(cliente.getId())).isEmpty();
        assertThat(fidelizacion.consultarSaldo(cliente.getId())).isZero();
        assertThat(stock.findBySucursalIdAndProductoId(sucursal.getId(), producto.getId())
                .orElseThrow().getCantidad()).isEqualTo(4);
    }

    @Test
    void protegeElSaldoAjenoYConservaLosAbonosManuales() throws Exception {
        var otro = usuario(Rol.CLIENTE);
        var admin = usuario(Rol.ADMIN);
        recompensas.save(Recompensa.builder().usuario(cliente).puntos(3).descripcion("Abono anterior").build());
        mvc.perform(get(RECOMPENSAS + "/saldo", cliente.getId()).with(httpBasic(otro.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(post(RECOMPENSAS, cliente.getId()).with(csrf()).with(httpBasic(cliente.getEmail(), PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"puntos\":50}"))
                .andExpect(status().isForbidden());
        mvc.perform(get(RECOMPENSAS + "/saldo", cliente.getId()).with(httpBasic(admin.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.puntos").value(3));
    }

    private Void abonar(CyclicBarrier salida, Long ventaId) throws Exception {
        salida.await(5, TimeUnit.SECONDS);
        fidelizacion.abonarPorVenta(ventaId);
        return null;
    }

    private Usuario usuario(Rol rol) {
        return usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password(encoder.encode(PASSWORD)).rol(rol).build());
    }
}
