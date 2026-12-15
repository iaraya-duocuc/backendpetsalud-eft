package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.HorarioVeterinario;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.HorarioVeterinarioRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AgendaVeterinariaService {

    static final int MINUTOS_POR_BLOQUE = 30;
    static final ZoneId ZONA_CLINICA = ZoneId.of("America/Santiago");

    private final SucursalRepository sucursales;
    private final HorarioVeterinarioRepository horarios;
    private final UsuarioRepository usuarios;
    private final CitaRepository citas;

    public AgendaVeterinariaService(SucursalRepository sucursales, HorarioVeterinarioRepository horarios,
                                    UsuarioRepository usuarios, CitaRepository citas) {
        this.sucursales = sucursales;
        this.horarios = horarios;
        this.usuarios = usuarios;
        this.citas = citas;
    }

    public List<Sucursal> listarSucursales() {
        return sucursales.findAllByOrderByNombreAscIdAsc();
    }

    public Sucursal crearSucursal(String nombre, String direccion, String comuna, String region) {
        return sucursales.save(new Sucursal(campoRequerido(nombre), campoRequerido(direccion),
                campoRequerido(comuna), campoRequerido(region)));
    }

    public Bloque habilitarHorario(Long sucursalId, Long veterinarioId, LocalDateTime inicio) {
        if (inicio == null || inicio.isBefore(LocalDateTime.now(ZONA_CLINICA))
                || inicio.getMinute() % MINUTOS_POR_BLOQUE != 0
                || inicio.getSecond() != 0 || inicio.getNano() != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Indica un horario futuro que comience en el minuto 00 o 30");
        }
        Sucursal sucursal = buscarSucursal(sucursalId);
        Usuario veterinario = buscarVeterinario(veterinarioId);
        try {
            return bloque(horarios.saveAndFlush(new HorarioVeterinario(sucursal, veterinario, inicio)),
                    sucursalId, veterinarioId);
        } catch (DataIntegrityViolationException exception) {
            if (horarios.existsByVeterinarioIdAndInicio(veterinarioId, inicio)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El veterinario ya tiene ese horario asignado");
            }
            throw exception;
        }
    }

    public List<Bloque> consultarDisponibilidad(Long sucursalId, Long veterinarioId, LocalDate fecha) {
        buscarSucursal(sucursalId);
        buscarVeterinario(veterinarioId);
        LocalDateTime desde = fecha.atStartOfDay();
        LocalDateTime hasta = fecha.plusDays(1).atStartOfDay();
        LocalDateTime ahora = LocalDateTime.now(ZONA_CLINICA);
        List<LocalDateTime> citasOcupadas = citas
                .findByVeterinarioIdAndFechaHoraGreaterThanAndFechaHoraLessThan(
                        veterinarioId, desde.minusMinutes(MINUTOS_POR_BLOQUE), hasta)
                .stream()
                .filter(cita -> !Cita.esEstadoCancelado(cita.getEstado()))
                .map(cita -> cita.getFechaHora())
                .toList();
        return horarios.findBySucursalIdAndVeterinarioIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(
                        sucursalId, veterinarioId, desde, hasta)
                .stream()
                .map(horario -> bloque(horario, sucursalId, veterinarioId))
                .filter(bloque -> !bloque.inicio().isBefore(ahora))
                .filter(bloque -> citasOcupadas.stream().noneMatch(cita ->
                        cita.isBefore(bloque.fin()) && cita.plusMinutes(MINUTOS_POR_BLOQUE).isAfter(bloque.inicio())))
                .toList();
    }

    private Sucursal buscarSucursal(Long id) {
        return sucursales.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada"));
    }

    private Usuario buscarVeterinario(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el veterinario");
        }
        return usuarios.findById(id)
                .filter(usuario -> usuario.getRol() == Rol.VETERINARIO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veterinario no encontrado"));
    }

    private String campoRequerido(String valor) {
        if (valor == null || valor.isBlank() || valor.strip().length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Nombre, dirección, comuna y región deben contener entre 1 y 255 caracteres");
        }
        return valor.strip();
    }

    private Bloque bloque(HorarioVeterinario horario, Long sucursalId, Long veterinarioId) {
        return new Bloque(horario.getId(), sucursalId, veterinarioId, horario.getInicio(),
                horario.getInicio().plusMinutes(MINUTOS_POR_BLOQUE));
    }

    public record Bloque(Long id, Long sucursalId, Long veterinarioId, LocalDateTime inicio, LocalDateTime fin) {}
}
