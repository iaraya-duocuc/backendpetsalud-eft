package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.HorarioVeterinario;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.error.ConflictoOperacion;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.HorarioVeterinarioRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.petsalud.backendpetsalud.service.AgendaVeterinariaService.MINUTOS_POR_BLOQUE;
import static com.petsalud.backendpetsalud.service.AgendaVeterinariaService.ZONA_CLINICA;

@Service
public class CitaServiceImpl implements CitaService {

    private final CitaRepository citaRepository;
    private final MascotaRepository mascotaRepository;
    private final UsuarioRepository usuarioRepository;
    private final HorarioVeterinarioRepository horarios;

    public CitaServiceImpl(CitaRepository citaRepository, MascotaRepository mascotaRepository,
                           UsuarioRepository usuarioRepository, HorarioVeterinarioRepository horarios) {
        this.citaRepository = citaRepository;
        this.mascotaRepository = mascotaRepository;
        this.usuarioRepository = usuarioRepository;
        this.horarios = horarios;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Cita agendarCita(Long mascotaId, Long veterinarioId, Long sucursalId, LocalDateTime fechaHora, String motivo) {
        Usuario veterinario = usuarioRepository.buscarParaActualizar(veterinarioId)
                .filter(usuario -> usuario.getRol() == Rol.VETERINARIO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veterinario no encontrado"));
        Mascota mascota = mascotaRepository.buscarParaActualizar(mascotaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mascota no encontrada"));

        HorarioVeterinario horario = buscarHorarioDisponible(veterinarioId, sucursalId, fechaHora);
        comprobarHorarioLibre(veterinarioId, mascotaId, fechaHora, null);
        return citaRepository.save(Cita.builder()
                .mascota(mascota)
                .veterinario(veterinario)
                .sucursal(horario.getSucursal())
                .fechaHora(fechaHora)
                .motivo(motivo)
                .estado("Agendada")
                .build());
    }

    @Override
    public Optional<Cita> obtenerCitaPorId(Long id) {
        return citaRepository.findById(id);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Cita actualizarEstadoCita(Long id, String nuevoEstado) {
        Cita cita = citaRepository.buscarParaActualizar(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cita no encontrada"));
        if (Cita.esEstadoCancelado(cita.getEstado()) && !Cita.esEstadoCancelado(nuevoEstado)) {
            Long veterinarioId = cita.getVeterinario() == null ? null : cita.getVeterinario().getId();
            Long mascotaId = cita.getMascota() == null ? null : cita.getMascota().getId();
            if (veterinarioId == null || cita.getFechaHora() == null) {
                throw new ConflictoOperacion("HORARIO_NO_DISPONIBLE", "Horario no disponible",
                        "La cita no tiene un horario válido.");
            }
            usuarioRepository.buscarParaActualizar(veterinarioId)
                    .filter(usuario -> usuario.getRol() == Rol.VETERINARIO)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veterinario no encontrado"));
            if (mascotaId != null) {
                mascotaRepository.buscarParaActualizar(mascotaId);
            }
            Long sucursalId = cita.getSucursal() == null ? null : cita.getSucursal().getId();
            HorarioVeterinario horario = buscarHorarioDisponible(veterinarioId, sucursalId, cita.getFechaHora());
            comprobarHorarioLibre(veterinarioId, mascotaId, cita.getFechaHora(), id);
            cita.setSucursal(horario.getSucursal());
        }
        cita.setEstado(nuevoEstado);
        return cita;
    }

    @Override
    @Transactional
    public void cancelarCita(Long id) {
        citaRepository.buscarParaActualizar(id).ifPresent(citaRepository::delete);
    }

    private HorarioVeterinario buscarHorarioDisponible(Long veterinarioId, Long sucursalId, LocalDateTime fechaHora) {
        return horarios.findByVeterinarioIdAndInicio(veterinarioId, fechaHora)
                .filter(bloque -> sucursalId == null || sucursalId.equals(bloque.getSucursal().getId()))
                .filter(bloque -> !bloque.getInicio().isBefore(LocalDateTime.now(ZONA_CLINICA)))
                .orElseThrow(() -> new ConflictoOperacion("HORARIO_NO_DISPONIBLE", "Horario no disponible",
                        "Selecciona un bloque futuro habilitado en la sucursal."));
    }

    private void comprobarHorarioLibre(Long veterinarioId, Long mascotaId, LocalDateTime inicio, Long citaExcluida) {
        if (citaRepository.hayCitaOcupada(veterinarioId, mascotaId,
                inicio.minusMinutes(MINUTOS_POR_BLOQUE), inicio.plusMinutes(MINUTOS_POR_BLOQUE), citaExcluida)) {
            throw new ConflictoOperacion("HORARIO_OCUPADO", "Horario ocupado",
                    "El veterinario o la mascota ya tiene una cita en el horario seleccionado.");
        }
    }

    @Override
    public List<Cita> listarCitasPorMascota(Long mascotaId) {
        return citaRepository.findByMascotaId(mascotaId);
    }

    @Override
    public List<Cita> listarCitasPorVeterinario(Long veterinarioId) {
        return citaRepository.findByVeterinarioId(veterinarioId);
    }

    @Override
    public List<Cita> listarCitasEntreFechas(LocalDateTime inicio, LocalDateTime fin) {
        return citaRepository.findByFechaHoraBetween(inicio, fin);
    }
}

