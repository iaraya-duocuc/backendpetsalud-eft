package com.petsalud.backendpetsalud.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.*;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private UsuarioDetailsService usuarioDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   @Value("${petsalud.jwt.secret:}") String secretoJwt) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .ignoringRequestMatchers(JwtIdentidadFilter::autenticadaPorJwt)
                )
                .authorizeRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers("/api/usuarios/registro", "/api/login").permitAll()
                        .requestMatchers("/api/sucursales/csrf").hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/sucursales", "/api/sucursales/*/disponibilidad")
                        .hasAuthority("ADMIN")
                        .requestMatchers("/api/proveedores", "/api/sucursales/*/pedidos-proveedor/**")
                        .hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/sucursales/*/stock/*",
                                "/api/sucursales/*/stock/*/reposicion").hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/expedientes").hasAnyAuthority("ADMIN", "VETERINARIO")
                        .requestMatchers(HttpMethod.PUT, "/api/expedientes/*").hasAnyAuthority("ADMIN", "VETERINARIO")
                        .requestMatchers(HttpMethod.DELETE, "/api/expedientes/*").hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/recompensas/usuario/*").hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/recompensas/*").hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/notificaciones/usuario/*", "/api/notificaciones/clientes")
                        .hasAuthority("ADMIN")
                        .requestMatchers("/api/reportes/ventas").hasAuthority("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/servicios").hasAuthority("ADMIN")
                        .requestMatchers("/api/admin/**").hasAuthority("ADMIN")
                        .requestMatchers("/api/veterinario/**").hasAnyAuthority("VETERINARIO", "ADMIN")
                        .anyRequest().authenticated()
                )
                .userDetailsService(usuarioDetailsService)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .addFilterBefore(new JwtIdentidadFilter(secretoJwt, usuarioDetailsService), CsrfFilter.class)
                .httpBasic(withDefaults());

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Necesario para la autenticación en AuthController
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
