package db.peronella.sample.common.config;

import db.peronella.contracts.error.ProblemDetails;
import db.peronella.contracts.tracing.TracingHeaders;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Central OpenAPI 3.1 configuration for {@code sample-service}.
 *
 * <p>Cross-cutting API contracts (RFC 7807 {@code ProblemDetail} error payloads, default {@code 400}
 * and {@code 500} error responses, and the {@code X-Correlation-Id} tracing header) are injected
 * globally here so individual {@code *Api} interfaces and controllers never repeat platform
 * boilerplate.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    private static final String PROBLEM_DETAIL_SCHEMA = "ProblemDetail";
    private static final String CORRELATION_HEADER_REF = "CorrelationIdHeader";
    private static final String PROBLEM_JSON = org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Bean
    OpenAPI sampleServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Sample Service API")
                        .version("v1")
                        .description("Peronella sample microservice API"));
    }

    /**
     * Registers shared OpenAPI component definitions once per spec so every operation can
     * reference {@code ProblemDetail} and {@code X-Correlation-Id} without duplication.
     */
    @Bean
    OpenApiCustomizer platformComponentsCustomizer() {
        return openApi -> {
            Components components = openApi.getComponents();
            if (components == null) {
                components = new Components();
                openApi.setComponents(components);
            }

            // Document RFC 7807 fields plus the platform extensions added by ProblemDetails & GlobalExceptionHandler.
            Schema<?> problemDetailSchema = new ObjectSchema()
                    .description("RFC 7807 Problem Details error response")
                    .addProperty("type", new StringSchema().format("uri").example("about:blank"))
                    .addProperty("title", new StringSchema().example("Validation Error"))
                    .addProperty("status", new IntegerSchema().format("int32").example(400))
                    .addProperty("detail", new StringSchema().example("Request validation failed"))
                    .addProperty("instance", new StringSchema().format("uri").example("/api/v1/sample/health"))
                    .addProperty(
                            ProblemDetails.TIMESTAMP_PROPERTY,
                            new StringSchema().format("date-time").example("2026-12-06T09:15:00Z"))
                    .addProperty(ProblemDetails.CORRELATION_ID_PROPERTY, new StringSchema().example("corr-sample-001"))
                    .addProperty(
                            ProblemDetails.ERRORS_PROPERTY,
                            new MapSchema()
                                    .additionalProperties(new StringSchema())
                                    .description("Field-level validation errors (present on 400 validation failures)"));

            components.addSchemas(PROBLEM_DETAIL_SCHEMA, problemDetailSchema);
            components.addHeaders(
                    CORRELATION_HEADER_REF,
                    new Header()
                            .description("End-to-end request correlation identifier echoed by CorrelationIdMdcFilter")
                            .schema(new StringSchema().example("corr-sample-001")));
        };
    }

    /**
     * Attaches the {@code X-Correlation-Id} response header and default {@code 400}/{@code 500}
     * RFC 7807 error responses to every endpoint unless the endpoint explicitly overrides them.
     */
    @Bean
    OperationCustomizer platformResponsesCustomizer() {
        return (operation, handlerMethod) -> {
            ApiResponses responses = operation.getResponses();
            if (responses == null) {
                responses = new ApiResponses();
                operation.setResponses(responses);
            }

            // Keep endpoint-specific 400/500 descriptions if an *Api interface declared its own.
            responses.putIfAbsent("400", defaultProblemResponse("Bad Request — invalid input or malformed JSON"));
            responses.putIfAbsent("500", defaultProblemResponse("Internal Server Error — unexpected failure"));

            // Every HTTP response leaves through CorrelationIdMdcFilter with X-Correlation-Id set.
            responses
                    .values()
                    .forEach(response -> response.addHeaderObject(
                            TracingHeaders.CORRELATION_ID,
                            new Header().$ref("#/components/headers/" + CORRELATION_HEADER_REF)));

            return operation;
        };
    }

    private static ApiResponse defaultProblemResponse(String description) {
        return new ApiResponse()
                .description(description)
                .content(new Content()
                        .addMediaType(
                                PROBLEM_JSON,
                                new MediaType()
                                        .schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_DETAIL_SCHEMA))));
    }
}
