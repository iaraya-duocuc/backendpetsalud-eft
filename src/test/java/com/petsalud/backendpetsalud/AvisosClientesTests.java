package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.controller.NotificacionController.Aviso;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:avisos",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false",
        "petsalud.recordatorios.cron=-"
})
@AutoConfigureMockMvc
@Transactional
class AvisosClientesTests {

    private static final String BANDEJA = "/api/notificaciones/usuario/{id}";
    private static final String PUBLICAR = "/api/notificaciones/clientes";
    private static final String PASSWORD = "ClaveLocalDePrueba";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private NotificacionRepository notificaciones;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordEncoder encoder;

    private Usuario cliente;
    private Usuario otroCliente;
    private Usuario veterinario;
    private Usuario admin;

    @BeforeEach
    void prepararDestinatarios() {
        cliente = usuario("cliente", Rol.CLIENTE);
        otroCliente = usuario("otro", Rol.CLIENTE);
        veterinario = usuario("vet", Rol.VETERINARIO);
        admin = usuario("admin", Rol.ADMIN);
    }

    @Test
    void publicaParaTodosLosClientesConEstadoDeLecturaIndividual() throws Exception {
        mvc.perform(publicar(post(PUBLICAR), admin, "ADOPCION", "Jornada de adopción"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.destinatarios").value(2));
        assertThat(notificaciones.findByUsuarioId(veterinario.getId())).isEmpty();
        assertThat(notificaciones.findByUsuarioId(admin.getId())).isEmpty();

        var avisoCliente = notificaciones.findByUsuarioId(cliente.getId()).get(0);
        var avisoOtro = notificaciones.findByUsuarioId(otroCliente.getId()).get(0);
        assertThat(avisoCliente.getId()).isNotEqualTo(avisoOtro.getId());
        mvc.perform(put("/api/notificaciones/{id}/leida", avisoCliente.getId()).with(csrf())
                        .with(httpBasic(otroCliente.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/notificaciones/{id}/leida", avisoCliente.getId()).with(csrf())
                        .with(httpBasic(cliente.getEmail(), PASSWORD)))
                .andExpect(status().isNoContent());
        mvc.perform(get(BANDEJA + "/no-leidas", cliente.getId()).with(httpBasic(cliente.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(BANDEJA + "/no-leidas", otroCliente.getId()).with(httpBasic(otroCliente.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("ADOPCION"))
                .andExpect(jsonPath("$[0].mensaje").value("Jornada de adopción"))
                .andExpect(jsonPath("$[0].leida").value(false));
    }

    @Test
    void publicaPromocionesYEventosSoloAlClienteSeleccionado() throws Exception {
        mvc.perform(publicar(post(BANDEJA, cliente.getId()), admin, "Promoción", "Descuento en alimentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("PROMOCION"))
                .andExpect(jsonPath("$.leida").value(false));
        mvc.perform(publicar(post(BANDEJA, cliente.getId()), admin, "EVENTO", "Taller de tenencia responsable"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("EVENTO"));
        mvc.perform(get(BANDEJA, otroCliente.getId()).with(httpBasic(otroCliente.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        assertThat(notificaciones.findByUsuarioId(cliente.getId())).hasSize(2);
    }

    @Test
    void restringeLaPublicacionAlAdministradorYValidaElAviso() throws Exception {
        mvc.perform(publicar(post(PUBLICAR), cliente, "EVENTO", "Aviso"))
                .andExpect(status().isForbidden());
        mvc.perform(publicar(post(BANDEJA, cliente.getId()), veterinario, "EVENTO", "Aviso"))
                .andExpect(status().isForbidden());
        mvc.perform(publicar(post(PUBLICAR), admin, "Recordatorio", "Aviso"))
                .andExpect(status().isBadRequest());
        mvc.perform(publicar(post(PUBLICAR), admin, "EVENTO", "   "))
                .andExpect(status().isBadRequest());
        mvc.perform(publicar(post(BANDEJA, veterinario.getId()), admin, "EVENTO", "Aviso"))
                .andExpect(status().isNotFound());
        assertThat(notificaciones.count()).isZero();
    }

    @Test
    void elRegistroPublicoSiempreCreaUnCliente() throws Exception {
        mvc.perform(post("/api/usuarios/registro").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"registro@petsalud.test","password":"ClaveLocalDePrueba","rol":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(post(PUBLICAR).with(csrf()).with(httpBasic("registro@petsalud.test", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tipo\":\"EVENTO\",\"mensaje\":\"Aviso\"}"))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder publicar(MockHttpServletRequestBuilder solicitud, Usuario actor,
                                                   String tipo, String mensaje) throws Exception {
        return solicitud.with(csrf()).with(httpBasic(actor.getEmail(), PASSWORD)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new Aviso(tipo, mensaje)));
    }

    private Usuario usuario(String nombre, Rol rol) {
        return usuarios.save(Usuario.builder().email(nombre + "@petsalud.test")
                .password(encoder.encode(PASSWORD)).rol(rol).build());
    }
}
