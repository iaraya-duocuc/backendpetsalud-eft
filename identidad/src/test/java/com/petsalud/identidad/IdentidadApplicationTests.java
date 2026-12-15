package com.petsalud.identidad;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.identidad.controller.AuthController.LoginRequest;
import com.petsalud.identidad.entity.Mascota;
import com.petsalud.identidad.entity.Rol;
import com.petsalud.identidad.entity.Usuario;
import com.petsalud.identidad.repository.MascotaRepository;
import com.petsalud.identidad.repository.UsuarioRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:identidad",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "petsalud.jwt.secret=" + IdentidadApplicationTests.TEST_SECRET
})
@AutoConfigureMockMvc
class IdentidadApplicationTests {

    static final String TEST_SECRET = "cGV0c2FsdWQtc2VjcmV0by1leGNsdXNpdm8tZGUtcHJ1ZWJh";
    private static final String PASSWORD = "ClaveDePrueba123";
    private static final String CREDENCIALES = """
            {"email":"cliente@petsalud.test","password":"ClaveDePrueba123"}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MascotaRepository mascotas;

    @Test
    @WithMockUser(authorities = "ADMIN")
    void exponeUsuariosYMascotas() throws Exception {
        mvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/mascotas/propietario/1"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    @WithMockUser
    void noExponeCitas() throws Exception {
        mvc.perform(get("/api/citas/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void registraClienteYPermiteUsarSuToken() throws Exception {
        mvc.perform(post("/api/usuarios/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cliente@petsalud.test","password":"ClaveDePrueba123","id":999,"rol":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
        var usuario = usuarios.findByEmail("cliente@petsalud.test").orElseThrow();
        assertThat(usuario.getId()).isNotEqualTo(999L);
        assertThat(usuario.getPassword()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, usuario.getPassword())).isTrue();

        mvc.perform(post("/api/usuarios/registro").contentType(MediaType.APPLICATION_JSON).content(CREDENCIALES))
                .andExpect(status().isConflict());

        var login = mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content(CREDENCIALES))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();
        String token = json.readTree(login.getResponse().getContentAsString()).get("token").asText();

        mvc.perform(get("/api/usuarios/{id}", usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente@petsalud.test"))
                .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                        .content(CREDENCIALES.replace(PASSWORD, "ClaveIncorrecta")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaSolicitudesSinTokenConTokenInvalidoOVencido() throws Exception {
        String vencido = Jwts.builder()
                .issuer("petsalud-identidad")
                .subject("1")
                .expiration(Date.from(Instant.EPOCH))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET)), Jwts.SIG.HS256)
                .compact();

        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, "Bearer invalido"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({
            "CLIENTE, 403, 204, 200, 403",
            "VETERINARIO, 403, 403, 403, 403",
            "ADMIN, 200, 204, 200, 204"
    })
    void aplicaPermisosPorRolConJwtReal(Rol rol, int listarUsuarios, int eliminarMascota,
                                       int escribirPerfil, int eliminarUsuario)
            throws Exception {
        var usuario = usuarios.save(Usuario.builder()
                .email("rol-" + rol.name() + "@petsalud.test")
                .password(passwordEncoder.encode(PASSWORD))
                .rol(rol)
                .build());
        var mascota = mascotas.save(Mascota.builder()
                .nombre("Luna").propietario(usuario).build());
        String credenciales = json.writeValueAsString(new LoginRequest(
                usuario.getEmail(), PASSWORD));
        var login = mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content(credenciales))
                .andExpect(status().isOk()).andReturn();
        String bearer = "Bearer " + json.readTree(login.getResponse().getContentAsString()).get("token").asText();

        mvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().is(listarUsuarios));
        mvc.perform(head("/api/usuarios").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().is(listarUsuarios));
        mvc.perform(get("/api/usuarios/{id}", usuario.getId()).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());
        mvc.perform(get("/api/mascotas/{id}", mascota.getId()).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());
        mvc.perform(put("/api/usuarios/{id}", usuario.getId()).header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Sol\"}"))
                .andExpect(status().is(escribirPerfil));
        mvc.perform(put("/api/mascotas/{id}", mascota.getId()).header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Sol\"}"))
                .andExpect(status().is(escribirPerfil));
        mvc.perform(post("/api/mascotas/propietario/{id}", usuario.getId()).header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Luna\"}"))
                .andExpect(status().is(escribirPerfil));
        mvc.perform(delete("/api/mascotas/{id}", mascota.getId()).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().is(eliminarMascota));
        mvc.perform(delete("/api/usuarios/{id}", Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().is(eliminarUsuario));
    }
}
