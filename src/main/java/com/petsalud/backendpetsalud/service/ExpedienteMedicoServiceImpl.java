package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

@Service
public class ExpedienteMedicoServiceImpl implements ExpedienteMedicoService {

    private final ExpedienteMedicoRepository expedientes;
    private final MascotaRepository mascotas;
    private final UsuarioRepository usuarios;

    public ExpedienteMedicoServiceImpl(ExpedienteMedicoRepository expedientes, MascotaRepository mascotas,
                                       UsuarioRepository usuarios) {
        this.expedientes = expedientes;
        this.mascotas = mascotas;
        this.usuarios = usuarios;
    }

    @Override
    public ExpedienteMedico agregarRegistro(Long mascotaId, Long veterinarioId, ExpedienteMedico datos,
                                            UsuarioDetails actor) {
        verificarAutor(veterinarioId, actor);
        Mascota mascota = buscarMascota(mascotaId);
        Usuario veterinario = usuarios.findById(veterinarioId)
                .filter(usuario -> usuario.getRol() == Rol.VETERINARIO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veterinario no encontrado"));
        ExpedienteMedico expediente = ExpedienteMedico.builder()
                .mascota(mascota)
                .veterinario(veterinario)
                .fecha(LocalDateTime.now(AgendaVeterinariaService.ZONA_CLINICA))
                .build();
        aplicarDatos(expediente, datos);
        return expedientes.save(expediente);
    }

    @Override
    public ExpedienteMedico obtenerRegistroPorId(Long id, UsuarioDetails actor) {
        ExpedienteMedico expediente = buscarExpediente(id);
        verificarLectura(expediente.getMascota(), actor);
        return expediente;
    }

    @Override
    public List<ExpedienteMedico> listarRegistrosPorMascota(Long mascotaId, UsuarioDetails actor) {
        verificarLectura(buscarMascota(mascotaId), actor);
        return expedientes.findByMascotaIdOrderByFechaDescIdDesc(mascotaId);
    }

    @Override
    @Transactional
    public ExpedienteMedico actualizarRegistro(Long id, ExpedienteMedico datos, UsuarioDetails actor) {
        ExpedienteMedico expediente = buscarExpediente(id);
        Usuario veterinario = expediente.getVeterinario();
        verificarAutor(veterinario == null ? null : veterinario.getId(), actor);
        aplicarDatos(expediente, datos);
        return expediente;
    }

    @Override
    public void eliminarRegistro(Long id) {
        expedientes.deleteById(id);
    }

    private void verificarLectura(Mascota mascota, UsuarioDetails actor) {
        if (actor == null || (actor.getRol() == Rol.CLIENTE
                && (mascota == null || mascota.getPropietario() == null
                    || !actor.getId().equals(mascota.getPropietario().getId())))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sin acceso al expediente médico");
        }
    }

    private void verificarAutor(Long veterinarioId, UsuarioDetails actor) {
        if (actor == null || (actor.getRol() != Rol.ADMIN
                && (actor.getRol() != Rol.VETERINARIO || !actor.getId().equals(veterinarioId)))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sin permiso para modificar el expediente");
        }
    }

    private void aplicarDatos(ExpedienteMedico expediente, ExpedienteMedico datos) {
        LocalDate fechaAtencion = expediente.getFecha() == null
                ? null : expediente.getFecha().toLocalDate();
        if (fechaAtencion != null && Stream.of(datos.getFechaProximoControl(), datos.getFechaProximaVacuna(),
                        datos.getFechaProximaDesparasitacion())
                .anyMatch(fecha -> fecha != null && fecha.isBefore(fechaAtencion))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Las fechas de seguimiento deben ser iguales o posteriores a la atención");
        }
        expediente.setDescripcion(datos.getDescripcion());
        expediente.setDiagnostico(datos.getDiagnostico());
        expediente.setTratamiento(datos.getTratamiento());
        expediente.setVacunaciones(datos.getVacunaciones());
        expediente.setResultadosLaboratorio(datos.getResultadosLaboratorio());
        expediente.setFechaProximoControl(datos.getFechaProximoControl());
        expediente.setFechaProximaVacuna(datos.getFechaProximaVacuna());
        expediente.setFechaProximaDesparasitacion(datos.getFechaProximaDesparasitacion());
    }

    private Mascota buscarMascota(Long id) {
        return mascotas.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mascota no encontrada"));
    }

    private ExpedienteMedico buscarExpediente(Long id) {
        return expedientes.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expediente no encontrado"));
    }
}
