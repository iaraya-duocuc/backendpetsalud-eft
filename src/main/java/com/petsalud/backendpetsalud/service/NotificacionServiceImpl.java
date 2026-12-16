package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.service.NotificacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class NotificacionServiceImpl implements NotificacionService {

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Override
    public Notificacion enviarNotificacion(Long usuarioId, String tipo, String mensaje) {
        String categoria = categoriaDeAviso(tipo);
        String contenido = validarMensaje(mensaje);
        Usuario cliente = usuarioRepository.findById(usuarioId)
                .filter(usuario -> usuario.getRol() == Rol.CLIENTE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
        return notificacionRepository.save(crearAviso(cliente, categoria, contenido,
                LocalDateTime.now(AgendaVeterinariaService.ZONA_CLINICA)));
    }

    @Override
    @Transactional
    public int publicarParaClientes(String tipo, String mensaje) {
        String categoria = categoriaDeAviso(tipo);
        String contenido = validarMensaje(mensaje);
        LocalDateTime fecha = LocalDateTime.now(AgendaVeterinariaService.ZONA_CLINICA);
        List<Notificacion> avisos = usuarioRepository.findByRol(Rol.CLIENTE).stream()
                .map(cliente -> crearAviso(cliente, categoria, contenido, fecha))
                .toList();
        return notificacionRepository.saveAll(avisos).size();
    }

    private Notificacion crearAviso(Usuario cliente, String tipo, String mensaje, LocalDateTime fecha) {
        return Notificacion.builder()
                .usuario(cliente)
                .mensaje(mensaje)
                .tipo(tipo)
                .fecha(fecha)
                .leida(false)
                .build();
    }

    private String validarMensaje(String mensaje) {
        if (mensaje == null || mensaje.isBlank() || mensaje.strip().length() > 400) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El mensaje debe contener entre 1 y 400 caracteres");
        }
        return mensaje.strip();
    }

    private String categoriaDeAviso(String tipo) {
        String categoria = tipo == null ? "" : Normalizer.normalize(tipo.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
        return switch (categoria) {
            case "PROMOCION", "ADOPCION", "EVENTO" -> categoria;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de aviso no admitido");
        };
    }

    @Override
    public Optional<Notificacion> obtenerNotificacionPorId(Long id) {
        return notificacionRepository.findById(id);
    }

    @Override
    public List<Notificacion> listarNotificacionesPorUsuario(Long usuarioId) {
        return notificacionRepository.findByUsuarioId(usuarioId);
    }

    @Override
    public List<Notificacion> listarNotificacionesNoLeidas(Long usuarioId) {
        return notificacionRepository.findByLeidaFalseAndUsuarioId(usuarioId);
    }

    @Override
    public void marcarComoLeida(Long id) {
        notificacionRepository.findById(id).ifPresent(notificacion -> {
            notificacion.setLeida(true);
            notificacionRepository.save(notificacion);
        });
    }

    @Override
    public void eliminarNotificacion(Long id) {
        notificacionRepository.findById(id).ifPresent(notificacion -> {
            if (notificacion.getTipoRecordatorio() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Los recordatorios automáticos se pueden marcar como leídos");
            }
            notificacionRepository.delete(notificacion);
        });
    }
}
