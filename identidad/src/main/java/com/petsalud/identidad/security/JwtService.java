package com.petsalud.identidad.security;

import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private static final String ISSUER = "petsalud-identidad";
    private static final Duration VIGENCIA = Duration.ofHours(1);

    private final SecretKey clave;
    private final JwtParser parser;

    public JwtService(@Value("${petsalud.jwt.secret}") String secretoBase64) {
        this.clave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretoBase64));
        this.parser = Jwts.parser().verifyWith(clave).requireIssuer(ISSUER).build();
    }

    public String emitirToken(UsuarioDetails usuario) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(usuario.getId().toString())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(VIGENCIA)))
                .signWith(clave, Jwts.SIG.HS256)
                .compact();
    }

    public long obtenerUsuarioId(String token) {
        return Long.parseLong(parser.parseSignedClaims(token).getPayload().getSubject());
    }
}
