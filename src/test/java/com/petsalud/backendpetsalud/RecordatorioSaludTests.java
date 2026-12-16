package com.petsalud.backendpetsalud;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Notificacion.TipoRecordatorio;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.service.RecordatorioSaludProgramado;
import com.petsalud.backendpetsalud.service.RecordatorioSaludService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recordatorios",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false",
        "petsalud.recordatorios.cron=-"
})
@AutoConfigureMockMvc
class RecordatorioSaludTests {

    private static final String PASSWORD = "ClaveLocalDePrueba";
    private static final String BANDEJA = "/api/notificaciones/usuario/{id}";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Santiago"));

    @Autowired private MockMvc mvc;
    @Autowired private RecordatorioSaludService recordatorios;
    @Autowired private RecordatorioSaludProgramado tarea;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private MascotaRepository mascotas;
    @Autowired private ExpedienteMedicoRepository expedientes;
    @Autowired private NotificacionRepository notificaciones;
    @Autowired private PasswordEncoder encoder;

    private Usuario propietario;
    private Mascota mascota;

    @BeforeEach
    void prepararMascota() {
        propietario = crearCliente();
        mascota = mascotas.save(Mascota.builder().nombre("Luna").propietario(propietario).build());
    }

    @Test
    void generaTresTiposSoloDentroDelPlazoYDeduplicaExpedientes() {
        guardarSeguimiento(mascota, HOY, HOY, HOY.plusDays(3));
        guardarSeguimiento(mascota, HOY, HOY.plusDays(4), HOY.minusDays(1));
        guardarSeguimiento(mascotas.save(Mascota.builder().nombre("Sin dueño").build()), HOY, null, null);
        tarea.generarRecordatorios();
        tarea.generarRecordatorios();

        var avisos = notificaciones.findByUsuarioId(propietario.getId());
        assertThat(avisos).hasSize(3).allSatisfy(aviso -> {
            assertThat(aviso.getMascotaId()).isEqualTo(mascota.getId());
            assertThat(aviso.getMensaje()).contains("Luna").doesNotContain("Diagnóstico privado");
            assertThat(aviso.getLeida()).isFalse();
        });
        assertThat(avisos).extracting(Notificacion::getTipoRecordatorio)
                .containsExactlyInAnyOrder(TipoRecordatorio.CONTROL, TipoRecordatorio.VACUNA,
                        TipoRecordatorio.DESPARASITACION);
        assertThat(avisos).extracting(Notificacion::getFechaRecordatorio)
                .containsExactlyInAnyOrder(HOY, HOY, HOY.plusDays(3));
    }

    @Test
    void dosEjecucionesSimultaneasSoloGuardanUnAvisoPorMascotaTipoYFecha() throws Exception {
        guardarSeguimiento(mascota, HOY.plusDays(1), null, null);
        var salida = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primero = executor.submit(() -> ejecutar(salida));
            var segundo = executor.submit(() -> ejecutar(salida));
            primero.get(10, TimeUnit.SECONDS);
            segundo.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
        assertThat(notificaciones.findByUsuarioId(propietario.getId())).hasSize(1);
    }

    @Test
    void soloElDestinatarioPuedeLeerElAvisoYSuLecturaNoLoRegenera() throws Exception {
        var tercero = crearCliente();
        guardarSeguimiento(mascota, null, HOY.plusDays(1), null);
        recordatorios.generar(HOY);
        var aviso = notificaciones.findByUsuarioId(propietario.getId()).get(0);

        mvc.perform(get(BANDEJA + "/no-leidas", propietario.getId()).with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipoRecordatorio").value("VACUNA"))
                .andExpect(jsonPath("$[0].usuario.password").doesNotExist());
        mvc.perform(get(BANDEJA + "/no-leidas", propietario.getId()).with(httpBasic(tercero.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/notificaciones/{id}/leida", aviso.getId()).with(csrf())
                        .with(httpBasic(tercero.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/notificaciones/{id}/leida", aviso.getId()).with(csrf())
                        .with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/notificaciones/{id}", aviso.getId()).with(csrf())
                        .with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isConflict());

        recordatorios.generar(HOY);
        mvc.perform(get(BANDEJA + "/no-leidas", propietario.getId()).with(httpBasic(propietario.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        assertThat(notificaciones.findByUsuarioId(propietario.getId())).singleElement()
                .extracting(Notificacion::getLeida).isEqualTo(true);
    }

    private Void ejecutar(CyclicBarrier salida) throws Exception {
        salida.await(5, TimeUnit.SECONDS);
        recordatorios.generar(HOY);
        return null;
    }

    private void guardarSeguimiento(Mascota animal, LocalDate control, LocalDate vacuna, LocalDate desparasitacion) {
        expedientes.save(ExpedienteMedico.builder().mascota(animal).diagnostico("Diagnóstico privado")
                .fechaProximoControl(control).fechaProximaVacuna(vacuna)
                .fechaProximaDesparasitacion(desparasitacion).build());
    }

    private Usuario crearCliente() {
        return usuarios.save(Usuario.builder().email(UUID.randomUUID() + "@petsalud.test")
                .password(encoder.encode(PASSWORD)).rol(Rol.CLIENTE).build());
    }
}
