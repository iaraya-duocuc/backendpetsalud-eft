package com.petsalud.backendpetsalud;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.oneOf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:inventario",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class StockSucursalTests {

    private static final String INVENTARIO = "/api/sucursales/{sucursalId}/stock";
    private static final String EXISTENCIA = INVENTARIO + "/{productoId}";

    @Autowired private MockMvc mvc;
    @Autowired private SucursalRepository sucursales;
    @Autowired private ProductoRepository productos;

    private Sucursal santiago;
    private Sucursal valparaiso;
    private Producto producto;

    @BeforeEach
    void prepararCatalogoYSucursales() {
        santiago = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        valparaiso = sucursales.save(new Sucursal("Valparaíso", "Calle 1", "Valparaíso", "Valparaíso"));
        producto = productos.save(Producto.builder().nombre("Alimento seco").stock(20).build());
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void registraCantidadesIndependientesYPermiteDejarUnaSucursalEnCero() throws Exception {
        mvc.perform(ajuste(santiago.getId(), producto.getId(), 8)).andExpect(status().isOk());
        mvc.perform(ajuste(valparaiso.getId(), producto.getId(), 5)).andExpect(status().isOk());
        mvc.perform(ajuste(santiago.getId(), producto.getId(), 0)).andExpect(status().isOk());
        mvc.perform(ajuste(santiago.getId(), producto.getId(), 0)).andExpect(status().isOk());

        mvc.perform(get(EXISTENCIA, santiago.getId(), producto.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(0));
        mvc.perform(get(EXISTENCIA, valparaiso.getId(), producto.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(5));
        mvc.perform(get(INVENTARIO, santiago.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualTo(20);
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void filtraStockBajoSoloDentroDeLaSucursal() throws Exception {
        var medicamento = productos.save(Producto.builder().nombre("Medicamento").build());
        mvc.perform(ajuste(santiago.getId(), producto.getId(), 5)).andExpect(status().isOk());
        mvc.perform(ajuste(santiago.getId(), medicamento.getId(), 2)).andExpect(status().isOk());
        mvc.perform(ajuste(valparaiso.getId(), producto.getId(), 1)).andExpect(status().isOk());

        mvc.perform(get(INVENTARIO, santiago.getId()).param("cantidad", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreProducto").value("Medicamento"))
                .andExpect(jsonPath("$[0].cantidad").value(2));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void rechazaCantidadesInvalidasYReferenciasInexistentes() throws Exception {
        mvc.perform(ajuste(santiago.getId(), producto.getId(), -1)).andExpect(status().isBadRequest());
        mvc.perform(put(EXISTENCIA, santiago.getId(), producto.getId()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(EXISTENCIA, santiago.getId(), producto.getId()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":1.5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(ajuste(Long.MAX_VALUE, producto.getId(), 1)).andExpect(status().isNotFound());
        mvc.perform(ajuste(santiago.getId(), Long.MAX_VALUE, 1)).andExpect(status().isNotFound());
        mvc.perform(get(EXISTENCIA, santiago.getId(), producto.getId())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void permiteConsultarPeroRestringeLosAjustesAlAdministrador() throws Exception {
        mvc.perform(get(INVENTARIO, santiago.getId())).andExpect(status().isOk());
        mvc.perform(ajuste(santiago.getId(), producto.getId(), 1)).andExpect(status().isForbidden());
    }

    @Test
    void ajustesInicialesSimultaneosMantienenUnaSolaExistencia() throws Exception {
        var salida = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primera = executor.submit(() -> ajustarComoAdmin(salida, 7));
            var segunda = executor.submit(() -> ajustarComoAdmin(salida, 9));
            assertThat(primera.get(10, TimeUnit.SECONDS)).isEqualTo(200);
            assertThat(segunda.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            executor.shutdownNow();
        }

        mvc.perform(get(INVENTARIO, santiago.getId()).with(user("cliente")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].cantidad").value(oneOf(7, 9)));
    }

    private int ajustarComoAdmin(CyclicBarrier salida, int cantidad) throws Exception {
        salida.await(5, TimeUnit.SECONDS);
        return mvc.perform(ajuste(santiago.getId(), producto.getId(), cantidad)
                        .with(user("admin").authorities(new SimpleGrantedAuthority("ADMIN"))))
                .andReturn().getResponse().getStatus();
    }

    private MockHttpServletRequestBuilder ajuste(Long sucursalId, Long productoId, int cantidad) {
        return put(EXISTENCIA, sucursalId, productoId).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":" + cantidad + "}");
    }
}
