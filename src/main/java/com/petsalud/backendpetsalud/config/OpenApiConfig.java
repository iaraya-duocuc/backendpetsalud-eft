package com.petsalud.backendpetsalud.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";
    private static final String BASIC = "basicAuth";
    private static final String CSRF_TOKEN = "csrfToken";
    private static final String CSRF_COOKIE = "csrfCookie";

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("PETSALUD EFT · Backend principal").version("1.0")
                        .description("Agenda clínica, expedientes, inventario, ventas, reportes y notificaciones. "
                                + "Inicia sesión en Identidad y usa el JWT como Bearer. "
                                + "Con HTTP Basic, antes de cada escritura obtén la cookie XSRF-TOKEN "
                                + "y el encabezado X-XSRF-TOKEN en GET /api/citas/csrf. "
                                + "Los recursos con hipermedia incluyen enlaces en _links al solicitar application/hal+json."))
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").bearerFormat("JWT"))
                        .addSecuritySchemes(BASIC, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic"))
                        .addSecuritySchemes(CSRF_TOKEN, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER).name("X-XSRF-TOKEN"))
                        .addSecuritySchemes(CSRF_COOKIE, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE).name("XSRF-TOKEN")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .addSecurityItem(new SecurityRequirement().addList(BASIC));
    }

    @Bean
    OpenApiCustomizer documentarSeguridad() {
        return api -> api.getPaths().forEach((ruta, path) -> path.readOperationsMap().forEach((metodo, operacion) -> {
            boolean registroPublico = metodo == PathItem.HttpMethod.POST && ruta.equals("/api/usuarios/registro");
            boolean escritura = metodo == PathItem.HttpMethod.POST || metodo == PathItem.HttpMethod.PUT
                    || metodo == PathItem.HttpMethod.PATCH || metodo == PathItem.HttpMethod.DELETE;
            if (escritura) {
                SecurityRequirement seguridad = new SecurityRequirement().addList(CSRF_TOKEN).addList(CSRF_COOKIE);
                if (!registroPublico) {
                    seguridad.addList(BASIC);
                }
                operacion.setSecurity(List.of(new SecurityRequirement().addList(BEARER), seguridad));
            }
            if (escritura || ruta.equals("/api/reportes/ventas")) {
                operacion.getResponses().putIfAbsent("400", new ApiResponse().description("Parámetros o datos inválidos"));
            }
            if (metodo == PathItem.HttpMethod.POST && ruta.equals("/api/citas")) {
                operacion.getResponses().putIfAbsent("409", respuestaConflicto("El horario está ocupado o no está disponible"));
            }
            if (metodo == PathItem.HttpMethod.POST && ruta.equals("/api/ventas")) {
                operacion.getResponses().putIfAbsent("409", respuestaConflicto("Stock insuficiente en la sucursal o precio inválido"));
            }
            if (!registroPublico) {
                operacion.getResponses().putIfAbsent("401", new ApiResponse().description("Credenciales ausentes o inválidas"));
            }
            operacion.getResponses().putIfAbsent("403", new ApiResponse().description("Acceso denegado o token CSRF inválido"));
        }));
    }

    private ApiResponse respuestaConflicto(String descripcion) {
        var problema = new ObjectSchema()
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema().example(409))
                .addProperty("detail", new StringSchema())
                .addProperty("codigo", new StringSchema());
        return new ApiResponse().description(descripcion).content(new Content()
                .addMediaType("application/problem+json", new MediaType().schema(problema)));
    }
}
