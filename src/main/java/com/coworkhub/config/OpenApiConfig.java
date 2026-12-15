package com.coworkhub.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.DateTimeSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.examples.Example;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI coworkhubOpenApi() {
        ObjectSchema errorSchema = new ObjectSchema();
        errorSchema.addProperty("error", new StringSchema().description("Descripción del error"));
        errorSchema.addProperty("codigo", new StringSchema().description("Código de error o regla RN-xx"));
        errorSchema.addProperty("timestamp", new DateTimeSchema().description("Instante UTC del error"));
        return new OpenAPI()
                .info(new Info()
                        .title("CoWorkHub API")
                        .version("1.0.0")
                        .description("API REST para administrar sedes, salas, miembros y reservas."))
                .components(new Components()
                        .addSchemas("ErrorResponse", errorSchema)
                        .addSecuritySchemes(
                                "bearerAuth",
                                new io.swagger.v3.oas.models.security.SecurityScheme()
                                        .type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }

    @Bean
    public GroupedOpenApi authApi() {
        return group("Auth", "/auth/**");
    }

    @Bean
    public GroupedOpenApi catalogApi() {
        return group("Catalogs", "/api/sedes/**", "/api/salas/**", "/api/equipamientos/**",
                "/api/servicios-adicionales/**", "/api/planes/**");
    }

    @Bean
    public GroupedOpenApi memberApi() {
        return group("Members", "/api/miembros/**");
    }

    @Bean
    public GroupedOpenApi availabilityApi() {
        return group("Availability", "/api/disponibilidad/**");
    }

    @Bean
    public GroupedOpenApi bookingApi() {
        return group("Bookings", "/api/reservas/**");
    }

    @Bean
    public OperationCustomizer standardErrorResponses() {
        return (operation, handlerMethod) -> {
            ApiResponses responses = operation.getResponses();
            addErrorResponse(responses, "400", "Datos faltantes o con formato inválido", "VALIDATION");
            addErrorResponse(responses, "401", "Token ausente, inválido o vencido", "UNAUTHORIZED");
            addErrorResponse(responses, "403", "El usuario no tiene permiso", "FORBIDDEN");
            addErrorResponse(responses, "404", "El recurso no existe", "NOT_FOUND");
            addErrorResponse(responses, "409", "Regla de negocio o restricción de integridad violada", "RN-01");
            addErrorResponse(responses, "405", "Método HTTP no permitido", "METHOD_NOT_ALLOWED");
            addErrorResponse(responses, "415", "Tipo de contenido no soportado", "UNSUPPORTED_MEDIA_TYPE");
            return operation;
        };
    }

    private GroupedOpenApi group(String name, String... paths) {
        return GroupedOpenApi.builder().group(name).pathsToMatch(paths).build();
    }

    private void addErrorResponse(ApiResponses responses, String code, String description, String errorCode) {
        if (responses.containsKey(code)) {
            return;
        }
        Example example = new Example().value(new ErrorExample(
                description, errorCode, "2030-06-03T13:00:00Z"));
        MediaType media = new MediaType()
                .schema(new io.swagger.v3.oas.models.media.Schema<>().$ref("#/components/schemas/ErrorResponse"))
                .addExamples("error", example);
        responses.addApiResponse(code, new ApiResponse()
                .description(description)
                .content(new io.swagger.v3.oas.models.media.Content().addMediaType("application/json", media)));
    }

    private record ErrorExample(String error, String codigo, String timestamp) {
    }
}
