package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.hateoas.MediaTypes;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:openapi",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false",
        "petsalud.recordatorios.cron=-"
})
@AutoConfigureMockMvc
class OpenApiContractTests {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ProductoRepository productos;
    @Autowired private SucursalRepository sucursales;
    @Autowired private StockSucursalRepository stocks;

    @Test
    void publicaSwaggerYDocumentaBasicCsrfYLasRutasDelEft() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.components.securitySchemes.csrfToken.name").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.components.securitySchemes.csrfCookie.in").value("cookie"))
                .andExpect(jsonPath("$.paths['/api/citas'].post.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/citas'].post.security[1].basicAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/citas'].post.security[1].csrfToken").isArray())
                .andExpect(jsonPath("$.paths['/api/citas'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/ventas'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/reportes/ventas'].get").exists())
                .andExpect(jsonPath("$.paths['/api/notificaciones/clientes'].post").exists())
                .andExpect(jsonPath("$.paths['/api/citas/{id}'].get.responses['200'].content['application/hal+json']").exists())
                .andExpect(jsonPath("$.paths['/api/citas/{id}'].get.parameters.length()").value(1))
                .andExpect(jsonPath("$.paths['/api/usuarios/registro'].post.security[0].basicAuth").doesNotExist());
        mvc.perform(get("/api/reportes/ventas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void sigueElEnlaceHalDeStockHaciaElProducto() throws Exception {
        var producto = productos.save(Producto.builder().nombre("Alimento").build());
        var sucursal = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        stocks.save(new StockSucursal(sucursal, producto, 5));

        var respuesta = mvc.perform(get("/api/sucursales/{sucursalId}/stock/{productoId}",
                        sucursal.getId(), producto.getId()).accept(MediaTypes.HAL_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.cantidad").value(5))
                .andExpect(jsonPath("$._links.self.href").isString())
                .andReturn().getResponse();

        var enlace = json.readTree(respuesta.getContentAsString()).at("/_links/producto/href").asText();
        mvc.perform(get(URI.create(enlace)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Alimento"));
    }
}
