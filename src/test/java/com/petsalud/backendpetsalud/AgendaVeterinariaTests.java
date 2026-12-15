package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.controller.SucursalController.NuevaSucursal;
import com.petsalud.backendpetsalud.controller.SucursalController.NuevoHorario;
import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:agenda",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class AgendaVeterinariaTests {

    private static final String RUTA_SUCURSALES = "/api/sucursales";
    private static final String RUTA_HORARIOS = "/api/sucursales/{id}/disponibilidad";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private SucursalRepository sucursales;

    @Autowired
    private CitaRepository citas;

    @Test
    @WithMockUser(authorities = "ADMIN")
    void creaSucursalConElTokenCsrfYLaIncluyeEnElListado() throws Exception {
        mvc.perform(conCsrf(post(RUTA_SUCURSALES))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new NuevaSucursal("Santiago Centro", "Av. Alameda 120", "Santiago", "Metropolitana"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Santiago Centro"));
        mvc.perform(get(RUTA_SUCURSALES))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Santiago Centro')]").isNotEmpty());
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void filtraBloquesPorSucursalFechaYEstadoDeCitas() throws Exception {
        var sucursal = sucursal("Santiago");
        var otraSucursal = sucursal("Valparaíso");
        var veterinario = usuario("agenda@petsalud.test", Rol.VETERINARIO);
        LocalDate dia = LocalDate.now(ZoneId.of("America/Santiago")).plusDays(3);

        for (int hora = 9; hora <= 11; hora++) {
            mvc.perform(publicarHorario(sucursal, veterinario, dia.atTime(hora, 0)))
                    .andExpect(status().isCreated());
        }
        mvc.perform(publicarHorario(otraSucursal, veterinario, dia.atTime(12, 0)))
                .andExpect(status().isCreated());
        mvc.perform(publicarHorario(sucursal, veterinario, dia.plusDays(1).atTime(9, 0)))
                .andExpect(status().isCreated());

        citas.save(Cita.builder().veterinario(veterinario).fechaHora(dia.atTime(8, 45)).estado("Agendada").build());
        citas.save(Cita.builder().veterinario(veterinario).fechaHora(dia.atTime(10, 0)).estado("Cancelada").build());

        mvc.perform(get(RUTA_HORARIOS, sucursal.getId())
                        .param("veterinarioId", veterinario.getId().toString()).param("fecha", dia.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].inicio").value(dia + "T10:00:00"))
                .andExpect(jsonPath("$[0].fin").value(dia + "T10:30:00"))
                .andExpect(jsonPath("$[1].inicio").value(dia + "T11:00:00"));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void rechazaHorariosDuplicadosInvalidosYSinVeterinario() throws Exception {
        var sucursal = sucursal("Providencia");
        var otraSucursal = sucursal("Viña del Mar");
        var veterinario = usuario("turnos@petsalud.test", Rol.VETERINARIO);
        var cliente = usuario("cliente-agenda@petsalud.test", Rol.CLIENTE);
        LocalDateTime inicio = LocalDate.now(ZoneId.of("America/Santiago")).plusDays(3).atTime(9, 0);

        mvc.perform(publicarHorario(sucursal, veterinario, inicio)).andExpect(status().isCreated());
        mvc.perform(publicarHorario(otraSucursal, veterinario, inicio)).andExpect(status().isConflict());
        mvc.perform(publicarHorario(sucursal, veterinario, inicio.plusMinutes(15))).andExpect(status().isBadRequest());
        mvc.perform(publicarHorario(sucursal, veterinario, inicio.minusDays(5))).andExpect(status().isBadRequest());
        mvc.perform(publicarHorario(sucursal, cliente, inicio)).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clientePuedeConsultarPeroNoPublicar() throws Exception {
        var sucursal = sucursal("Quilpué");
        var veterinario = usuario("lectura-agenda@petsalud.test", Rol.VETERINARIO);
        LocalDate dia = LocalDate.now(ZoneId.of("America/Santiago")).plusDays(3);
        mvc.perform(get(RUTA_HORARIOS, sucursal.getId())
                        .param("veterinarioId", veterinario.getId().toString()).param("fecha", dia.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(publicarHorario(sucursal, veterinario, dia.atTime(9, 0)))
                .andExpect(status().isForbidden());
        mvc.perform(conCsrf(post(RUTA_SUCURSALES)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder publicarHorario(
            Sucursal sucursal, Usuario veterinario, LocalDateTime inicio) throws Exception {
        return conCsrf(post(RUTA_HORARIOS, sucursal.getId())).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new NuevoHorario(veterinario.getId(), inicio)));
    }

    private MockHttpServletRequestBuilder conCsrf(MockHttpServletRequestBuilder solicitud) throws Exception {
        var respuesta = mvc.perform(get(RUTA_SUCURSALES + "/csrf")
                        .with(user("admin-agenda").authorities(new SimpleGrantedAuthority("ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn().getResponse();
        var token = json.readTree(respuesta.getContentAsString());
        return solicitud.cookie(respuesta.getCookie("XSRF-TOKEN"))
                .header(token.get("headerName").asText(), token.get("token").asText());
    }

    private Sucursal sucursal(String nombre) {
        return sucursales.save(new Sucursal(nombre, "Calle 1", nombre, "Región"));
    }

    private Usuario usuario(String email, Rol rol) {
        return usuarios.save(Usuario.builder().email(email).password("solo-fixture").rol(rol).build());
    }
}
