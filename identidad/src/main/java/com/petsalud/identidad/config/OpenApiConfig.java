package com.petsalud.identidad.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("PETSALUD EFT · Identidad y perfiles").version("1.0")
                        .description("Registro, inicio de sesión y perfiles de usuarios y mascotas. "
                                + "Obtén el token en POST /api/login y escríbelo en Authorize. "
                                + "Solicita application/hal+json para consultar los enlaces de perfiles y mascotas."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean
    OpenApiCustomizer documentarSeguridad() {
        return api -> api.getPaths().forEach((ruta, path) -> path.readOperationsMap().forEach((metodo, operacion) -> {
            if (metodo == PathItem.HttpMethod.POST
                    && (ruta.equals("/api/login") || ruta.equals("/api/usuarios/registro"))) {
                operacion.setSecurity(List.of());
                if (ruta.equals("/api/login")) {
                    operacion.getResponses().putIfAbsent("401", new ApiResponse().description("Credenciales inválidas"));
                }
            } else {
                operacion.getResponses().putIfAbsent("401", new ApiResponse().description("JWT requerido, inválido o vencido"));
                operacion.getResponses().putIfAbsent("403", new ApiResponse().description("El usuario carece de permisos"));
            }
        }));
    }
}
