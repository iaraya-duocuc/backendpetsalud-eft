package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class RecompensaServiceImpl implements RecompensaService {

    private static final BigDecimal PESOS_POR_PUNTO = BigDecimal.valueOf(1000);
    private static final BigDecimal MAXIMO_PUNTOS = BigDecimal.valueOf(Integer.MAX_VALUE);

    private final RecompensaRepository recompensas;
    private final UsuarioRepository usuarios;
    private final VentaRepository ventas;

    public RecompensaServiceImpl(RecompensaRepository recompensas, UsuarioRepository usuarios, VentaRepository ventas) {
        this.recompensas = recompensas;
        this.usuarios = usuarios;
        this.ventas = ventas;
    }

    @Override
    public Recompensa agregarRecompensa(Long usuarioId, Recompensa datos) {
        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        return recompensas.save(Recompensa.builder()
                .usuario(usuario)
                .puntos(datos.getPuntos())
                .descripcion(datos.getDescripcion())
                .fecha(LocalDateTime.now())
                .build());
    }

    @Override
    public Optional<Recompensa> obtenerRecompensaPorId(Long id) {
        return recompensas.findById(id);
    }

    @Override
    public List<Recompensa> listarRecompensasPorUsuario(Long usuarioId) {
        return recompensas.findByUsuarioId(usuarioId);
    }

    @Override
    @Transactional
    public void eliminarRecompensa(Long id) {
        recompensas.findById(id).ifPresent(recompensa -> {
            if (recompensa.getVenta() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El abono está asociado a una venta");
            }
            recompensas.delete(recompensa);
        });
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void abonarPorVenta(Long ventaId) {
        Venta venta = ventas.buscarParaActualizar(ventaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venta no encontrada"));
        Usuario usuario = venta.getUsuario();
        if (usuario == null || usuario.getRol() != Rol.CLIENTE || venta.getTotal() == null
                || venta.getTotal().compareTo(PESOS_POR_PUNTO) < 0 || recompensas.existsByVentaId(ventaId)) {
            return;
        }
        int puntos = venta.getTotal().divideToIntegralValue(PESOS_POR_PUNTO).min(MAXIMO_PUNTOS).intValueExact();
        recompensas.save(Recompensa.builder()
                .usuario(usuario)
                .venta(venta)
                .puntos(puntos)
                .descripcion("Puntos por compra")
                .fecha(LocalDateTime.now())
                .build());
    }

    @Override
    public long consultarSaldo(Long usuarioId) {
        if (!usuarios.existsById(usuarioId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado");
        }
        return recompensas.saldoPorUsuario(usuarioId);
    }
}
