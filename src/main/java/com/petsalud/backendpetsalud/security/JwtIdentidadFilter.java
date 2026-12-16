package com.petsalud.backendpetsalud.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class JwtIdentidadFilter extends OncePerRequestFilter {

    private static final String EMISOR = "petsalud-identidad";
    private static final String JWT_VALIDADO = JwtIdentidadFilter.class.getName() + ".validado";
    private final JwtParser parser;
    private final UsuarioDetailsService usuarios;

    public JwtIdentidadFilter(String secretoBase64, UsuarioDetailsService usuarios) {
        this.usuarios = usuarios;
        this.parser = secretoBase64.isBlank() ? null : Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretoBase64)))
                .requireIssuer(EMISOR)
                .build();
    }

    public static boolean autenticadaPorJwt(HttpServletRequest request) {
        return Boolean.TRUE.equals(request.getAttribute(JWT_VALIDADO));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            chain.doFilter(request, response);
            return;
        }

        UsuarioDetails usuario = verificar(authorization.substring(7));
        if (usuario == null) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                usuario, null, usuario.getAuthorities()));
        SecurityContextHolder.setContext(contexto);
        request.setAttribute(JWT_VALIDADO, true);
        chain.doFilter(request, response);
    }

    private UsuarioDetails verificar(String token) {
        if (parser == null) {
            return null;
        }
        try {
            var firmado = parser.parseSignedClaims(token);
            var claims = firmado.getPayload();
            if (!"HS256".equals(firmado.getHeader().getAlgorithm()) || claims.getExpiration() == null) {
                return null;
            }
            long usuarioId = Long.parseLong(claims.getSubject());
            return usuarios.buscarPorId(usuarioId).orElse(null);
        } catch (JwtException | IllegalArgumentException exception) {
            return null;
        }
    }
}
