package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Notificacion.TipoRecordatorio;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class RecordatorioSaludService {

    private static final int DIAS_ANTICIPACION = 3;

    private final ExpedienteMedicoRepository expedientes;
    private final MascotaRepository mascotas;
    private final NotificacionRepository notificaciones;

    public RecordatorioSaludService(ExpedienteMedicoRepository expedientes, MascotaRepository mascotas,
                                    NotificacionRepository notificaciones) {
        this.expedientes = expedientes;
        this.mascotas = mascotas;
        this.notificaciones = notificaciones;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void generar(LocalDate hoy) {
        LocalDate hasta = hoy.plusDays(DIAS_ANTICIPACION);
        expedientes.buscarMascotasConSeguimiento(hoy, hasta).forEach(mascotaId ->
                mascotas.buscarParaActualizar(mascotaId)
                        .filter(mascota -> mascota.getPropietario() != null)
                        .ifPresent(mascota -> generarParaMascota(mascota, hoy, hasta)));
    }

    private void generarParaMascota(Mascota mascota, LocalDate desde, LocalDate hasta) {
        for (var expediente : expedientes.findByMascotaIdOrderByFechaDescIdDesc(mascota.getId())) {
            generarSiCorresponde(mascota, TipoRecordatorio.CONTROL, expediente.getFechaProximoControl(), desde, hasta);
            generarSiCorresponde(mascota, TipoRecordatorio.VACUNA, expediente.getFechaProximaVacuna(), desde, hasta);
            generarSiCorresponde(mascota, TipoRecordatorio.DESPARASITACION,
                    expediente.getFechaProximaDesparasitacion(), desde, hasta);
        }
    }

    private void generarSiCorresponde(Mascota mascota, TipoRecordatorio tipo, LocalDate fecha,
                                      LocalDate desde, LocalDate hasta) {
        if (fecha == null || fecha.isBefore(desde) || fecha.isAfter(hasta)
                || notificaciones.existsByMascotaIdAndTipoRecordatorioAndFechaRecordatorio(mascota.getId(), tipo, fecha)) {
            return;
        }
        String nombre = mascota.getNombre() == null || mascota.getNombre().isBlank() ? "tu mascota" : mascota.getNombre();
        String actividad = switch (tipo) {
            case CONTROL -> "control veterinario";
            case VACUNA -> "vacunación";
            case DESPARASITACION -> "desparasitación";
        };
        notificaciones.save(Notificacion.builder()
                .usuario(mascota.getPropietario())
                .tipo("Recordatorio")
                .mensaje("Tu recordatorio de " + actividad + " para " + nombre + " es el " + fecha + ".")
                .mascotaId(mascota.getId())
                .tipoRecordatorio(tipo)
                .fechaRecordatorio(fecha)
                .fecha(LocalDateTime.now(AgendaVeterinariaService.ZONA_CLINICA))
                .leida(false)
                .build());
    }
}
