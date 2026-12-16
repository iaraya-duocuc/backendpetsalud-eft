package com.petsalud.backendpetsalud;

import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:jwt-backend",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false",
        "petsalud.recordatorios.cron=-",
        "petsalud.jwt.secret=" + JwtIdentidadTests.CLAVE_LOCAL
})
@AutoConfigureMockMvc
class JwtIdentidadTests {

    static final String CLAVE_LOCAL = "cGV0c2FsdWQtc2VjcmV0by1leGNsdXNpdm8tZGUtcHJ1ZWJh";
    private static final String EMISOR = "petsalud-identidad";
    private static final String PASSWORD = "ClaveLocalDePrueba";
    private static final SecretKey FIRMA = Keys.hmacShaKeyFor(Decoders.BASE64.decode(CLAVE_LOCAL));

    @Autowired private MockMvc mvc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordEncoder encoder;

    @Test
    void usaElRolActualDelUsuarioEnUnJwtValido() throws Exception {
        Usuario usuario = guardarUsuario(Rol.ADMIN);
        String token = firmar(usuario.getId(), EMISOR, Instant.now().plusSeconds(60), FIRMA);

        mvc.perform(crearSucursal().header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated());
        usuario.setRol(Rol.CLIENTE);
        usuarios.save(usuario);
        mvc.perform(crearSucursal().header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/recompensas/usuario/{id}/saldo", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(usuario.getId().intValue()));
    }

    @Test
    void rechazaTokensVencidosConOtroEmisorOFirmaYUsuariosInexistentes() throws Exception {
        Usuario usuario = guardarUsuario(Rol.ADMIN);
        Instant vigente = Instant.now().plusSeconds(60);
        String[] rechazados = {
                firmar(usuario.getId(), EMISOR, Instant.now().minusSeconds(60), FIRMA),
                firmar(usuario.getId(), "otro-emisor", vigente, FIRMA),
                firmar(usuario.getId(), EMISOR, vigente, Jwts.SIG.HS256.key().build()),
                firmar(usuario.getId(), EMISOR, null, FIRMA),
                firmar(Long.MAX_VALUE, EMISOR, vigente, FIRMA)
        };
        for (String token : rechazados) {
            mvc.perform(crearSucursal().header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void basicSigueExigiendoCsrfParaEscrituras() throws Exception {
        Usuario admin = guardarUsuario(Rol.ADMIN);
        mvc.perform(crearSucursal().with(httpBasic(admin.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder crearSucursal() {
        return post("/api/sucursales").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre":"Sucursal JWT","direccion":"Calle 1","comuna":"Santiago","region":"Metropolitana"}
                        """);
    }

    private Usuario guardarUsuario(Rol rol) {
        return usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .rol(rol).password(encoder.encode(PASSWORD)).build());
    }

    private String firmar(Long id, String emisor, Instant vencimiento, SecretKey clave) {
        var token = Jwts.builder().subject(id.toString()).issuer(emisor).signWith(clave, Jwts.SIG.HS256);
        if (vencimiento != null) {
            token.expiration(Date.from(vencimiento));
        }
        return token.compact();
    }
}
