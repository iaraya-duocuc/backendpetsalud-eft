package com.petsalud.backendpetsalud;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.HorarioVeterinario;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.HorarioVeterinarioRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reservas",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@WithMockUser(authorities = "CLIENTE")
class ReservaCitaTests {

    @Autowired private MockMvc mvc;
    @Autowired private CitaRepository citas;
    @Autowired private HorarioVeterinarioRepository horarios;
    @Autowired private MascotaRepository mascotas;
    @Autowired private SucursalRepository sucursales;
    @Autowired private UsuarioRepository usuarios;

    private Sucursal sucursal;
    private Usuario veterinario;
    private Mascota mascota;
    private LocalDateTime inicio;

    @BeforeEach
    void prepararHorario() {
        sucursal = sucursales.save(new Sucursal("Santiago", "Calle 1", "Santiago", "Metropolitana"));
        veterinario = crearVeterinario();
        mascota = mascotas.save(Mascota.builder().nombre("Luna").build());
        inicio = LocalDate.now(ZoneId.of("America/Santiago")).plusDays(5).atTime(9, 0);
        horarios.save(new HorarioVeterinario(sucursal, veterinario, inicio));
    }

    @Test
    void reservaSoloUnBloquePublicadoEnLaSucursalCorrecta() throws Exception {
        mvc.perform(reserva(mascota, veterinario).param("sucursalId", Long.toString(Long.MAX_VALUE)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/citas").with(csrf())
                        .param("mascotaId", mascota.getId().toString())
                        .param("veterinarioId", veterinario.getId().toString())
                        .param("fechaHora", inicio.plusMinutes(30).toString()).param("motivo", "Control"))
                .andExpect(status().isConflict());
        mvc.perform(reserva(mascota, veterinario).param("sucursalId", sucursal.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sucursal.id").value(sucursal.getId().intValue()))
                .andExpect(jsonPath("$.estado").value("Agendada"))
                .andExpect(jsonPath("$.veterinario.password").doesNotExist());
        mvc.perform(get("/api/sucursales/{id}/disponibilidad", sucursal.getId())
                        .param("veterinarioId", veterinario.getId().toString())
                        .param("fecha", inicio.toLocalDate().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void soloUnaReservaSimultaneaPuedeOcuparAlVeterinarioOALaMascota(boolean mismoVeterinario) throws Exception {
        Usuario segundoVeterinario = mismoVeterinario ? veterinario : crearVeterinario();
        Mascota segundaMascota = mismoVeterinario ? mascotas.save(Mascota.builder().nombre("Sol").build()) : mascota;
        if (!mismoVeterinario) {
            horarios.save(new HorarioVeterinario(sucursal, segundoVeterinario, inicio));
        }
        var salida = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primera = executor.submit(solicitudConcurrente(salida, mascota, veterinario));
            var segunda = executor.submit(solicitudConcurrente(salida, segundaMascota, segundoVeterinario));
            assertThat(List.of(primera.get(10, TimeUnit.SECONDS), segunda.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void cancelarLiberaElBloqueYSoloPermiteReactivarSiSigueLibre() throws Exception {
        mvc.perform(reserva(mascota, veterinario)).andExpect(status().isOk());
        Cita primera = citas.findByVeterinarioId(veterinario.getId()).get(0);
        mvc.perform(put("/api/citas/{id}/estado", primera.getId()).with(csrf()).param("estado", "Cancelada"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/citas/{id}/estado", primera.getId()).with(csrf()).param("estado", "Agendada"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/citas/{id}/estado", primera.getId()).with(csrf()).param("estado", "Cancelada"))
                .andExpect(status().isOk());
        mvc.perform(reserva(mascota, veterinario)).andExpect(status().isOk());
        mvc.perform(put("/api/citas/{id}/estado", primera.getId()).with(csrf()).param("estado", "Agendada"))
                .andExpect(status().isConflict());
        assertThat(citas.findById(primera.getId()).orElseThrow().getEstado()).isEqualTo("Cancelada");
    }

    @Test
    void citaAnteriorSinSucursalTambienOcupaElBloqueCuandoSeSuperpone() throws Exception {
        citas.save(Cita.builder().veterinario(veterinario).fechaHora(inicio.minusMinutes(15))
                .estado("Agendada").build());
        mvc.perform(reserva(mascota, veterinario)).andExpect(status().isConflict());
    }

    private Callable<Integer> solicitudConcurrente(CyclicBarrier salida, Mascota animal, Usuario profesional) {
        return () -> {
            salida.await(5, TimeUnit.SECONDS);
            return mvc.perform(reserva(animal, profesional).with(user("cliente")))
                    .andReturn().getResponse().getStatus();
        };
    }

    private MockHttpServletRequestBuilder reserva(Mascota animal, Usuario profesional) {
        return post("/api/citas").with(csrf()).param("mascotaId", animal.getId().toString())
                .param("veterinarioId", profesional.getId().toString())
                .param("fechaHora", inicio.toString()).param("motivo", "Control");
    }

    private Usuario crearVeterinario() {
        return usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password("solo-fixture").rol(Rol.VETERINARIO).build());
    }
}
