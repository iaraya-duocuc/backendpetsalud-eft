package com.petsalud.backendpetsalud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:expedientes",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class ExpedienteMedicoTests {

    private static final String RUTA = "/api/expedientes";
    private static final String PASSWORD = "ClaveLocalDePrueba";
    private static final LocalDate MANANA = LocalDate.now(ZoneId.of("America/Santiago")).plusDays(1);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ExpedienteMedicoRepository expedientes;
    @Autowired private CitaRepository citas;
    @Autowired private MascotaRepository mascotas;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordEncoder encoder;

    private Usuario propietario;
    private Usuario veterinario;
    private Mascota mascota;

    @BeforeEach
    void prepararAtencion() {
        propietario = crearUsuario(Rol.CLIENTE);
        veterinario = crearUsuario(Rol.VETERINARIO);
        mascota = mascotas.save(Mascota.builder().nombre("Luna").propietario(propietario).build());
    }

    @Test
    void registraAtencionYElPropietarioConsultaLasTresFechasDeSeguimiento() throws Exception {
        ExpedienteMedico datos = ExpedienteMedico.builder()
                .id(Long.MAX_VALUE)
                .descripcion("Control preventivo").diagnostico("Sin hallazgos").tratamiento("Observación")
                .vacunaciones("Vacuna antirrábica").resultadosLaboratorio("Hemograma normal")
                .fechaProximoControl(MANANA).fechaProximaVacuna(MANANA.plusMonths(1))
                .fechaProximaDesparasitacion(MANANA.plusMonths(2)).build();

        var registro = mvc.perform(registrar(veterinario, veterinario, datos))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.veterinario.password").doesNotExist())
                .andExpect(jsonPath("$.mascota.propietario").doesNotExist())
                .andReturn().getResponse();
        long id = json.readTree(registro.getContentAsString()).get("id").asLong();
        assertThat(id).isNotEqualTo(Long.MAX_VALUE);

        mvc.perform(get(RUTA + "/mascota/{mascotaId}", mascota.getId())
                        .with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value((int) id))
                .andExpect(jsonPath("$[0].diagnostico").value("Sin hallazgos"))
                .andExpect(jsonPath("$[0].tratamiento").value("Observación"))
                .andExpect(jsonPath("$[0].vacunaciones").value("Vacuna antirrábica"))
                .andExpect(jsonPath("$[0].resultadosLaboratorio").value("Hemograma normal"))
                .andExpect(jsonPath("$[0].fechaProximoControl").value(MANANA.toString()))
                .andExpect(jsonPath("$[0].fechaProximaVacuna").value(MANANA.plusMonths(1).toString()))
                .andExpect(jsonPath("$[0].fechaProximaDesparasitacion").value(MANANA.plusMonths(2).toString()));
    }

    @Test
    void bloqueaLecturaAjenaYEvitaExponerElHistorialEnLaFichaDeMascota() throws Exception {
        var tercero = crearUsuario(Rol.CLIENTE);
        var expediente = expedienteHistorico();
        mvc.perform(get(RUTA + "/{id}", expediente.getId()).with(httpBasic(tercero.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(get(RUTA + "/mascota/{id}", mascota.getId()).with(httpBasic(tercero.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/mascotas/{id}", mascota.getId()).with(httpBasic(tercero.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expedientesMedicos").doesNotExist());
        mvc.perform(get(RUTA + "/{id}", expediente.getId()).with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostico").value("Diagnóstico previo"));
    }

    @Test
    void autorYAdministradorPuedenEditarPeroOtroVeterinarioNoPuedeSuplantarAlAutor() throws Exception {
        var otroVeterinario = crearUsuario(Rol.VETERINARIO);
        var admin = crearUsuario(Rol.ADMIN);
        var original = expedienteHistorico();
        var nuevosDatos = ExpedienteMedico.builder().diagnostico("Control actualizado")
                .fechaProximoControl(MANANA).build();

        mvc.perform(registrar(otroVeterinario, veterinario, nuevosDatos)).andExpect(status().isForbidden());
        mvc.perform(registrar(propietario, veterinario, nuevosDatos)).andExpect(status().isForbidden());
        mvc.perform(actualizar(original.getId(), otroVeterinario, nuevosDatos)).andExpect(status().isForbidden());
        mvc.perform(actualizar(original.getId(), veterinario, nuevosDatos))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaProximoControl").value(MANANA.toString()));
        mvc.perform(actualizar(original.getId(), admin, nuevosDatos)).andExpect(status().isOk());
        mvc.perform(delete(RUTA + "/{id}", original.getId()).with(csrf())
                        .with(httpBasic(veterinario.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(RUTA + "/{id}", original.getId()).with(csrf())
                        .with(httpBasic(admin.getEmail(), PASSWORD)))
                .andExpect(status().isNoContent());
        assertThat(expedientes.findById(original.getId())).isEmpty();
    }

    @Test
    void rechazaUnaFechaAnteriorALaAtencionSinModificarElRegistro() throws Exception {
        var original = expedienteHistorico();
        var datosInvalidos = ExpedienteMedico.builder().diagnostico("Intento de cambio")
                .fechaProximoControl(MANANA.minusYears(2)).build();
        mvc.perform(registrar(veterinario, veterinario, datosInvalidos)).andExpect(status().isBadRequest());
        mvc.perform(actualizar(original.getId(), veterinario, datosInvalidos)).andExpect(status().isBadRequest());
        assertThat(expedientes.findById(original.getId()).orElseThrow().getDiagnostico()).isEqualTo("Diagnóstico previo");
    }

    @Test
    void sigueElEnlaceHalDeCitaAlHistorialSoloComoPropietario() throws Exception {
        var expediente = expedienteHistorico();
        var cita = citas.save(Cita.builder().mascota(mascota).veterinario(veterinario).estado("Completada").build());
        var tercero = crearUsuario(Rol.CLIENTE);

        var detalle = mvc.perform(get("/api/citas/{id}", cita.getId())
                        .with(httpBasic(propietario.getEmail(), PASSWORD)).accept(MediaTypes.HAL_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href").isString())
                .andReturn().getResponse();
        var enlace = json.readTree(detalle.getContentAsString()).at("/_links/expedientes/href").asText();
        mvc.perform(get(URI.create(enlace)).with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(expediente.getId().intValue()));
        mvc.perform(get("/api/citas/{id}", cita.getId())
                        .with(httpBasic(tercero.getEmail(), PASSWORD)).accept(MediaTypes.HAL_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.expedientes").doesNotExist());
    }

    private MockHttpServletRequestBuilder registrar(Usuario actor, Usuario autor, ExpedienteMedico datos)
            throws Exception {
        return post(RUTA).with(csrf()).with(httpBasic(actor.getEmail(), PASSWORD))
                .param("mascotaId", mascota.getId().toString()).param("veterinarioId", autor.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(datos));
    }

    private MockHttpServletRequestBuilder actualizar(Long id, Usuario actor, ExpedienteMedico datos) throws Exception {
        return put(RUTA + "/{id}", id).with(csrf()).with(httpBasic(actor.getEmail(), PASSWORD))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(datos));
    }

    private ExpedienteMedico expedienteHistorico() {
        return expedientes.save(ExpedienteMedico.builder().mascota(mascota).veterinario(veterinario)
                .fecha(LocalDateTime.now().minusMonths(1)).diagnostico("Diagnóstico previo").build());
    }

    private Usuario crearUsuario(Rol rol) {
        return usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password(encoder.encode(PASSWORD)).rol(rol).build());
    }
}
