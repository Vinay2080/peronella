package db.peronella.sample.common.exception;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import db.peronella.contracts.tracing.TracingHeaders;
import db.peronella.sample.common.web.CorrelationIdMdcFilter;
import db.peronella.sample.health.HealthController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = {HealthController.class, GlobalExceptionHandlerTest.ProbeController.class})
@Import({GlobalExceptionHandlerTest.ProbeController.class, GlobalExceptionHandler.class, CorrelationIdMdcFilter.class})
class GlobalExceptionHandlerTest {

    private static final String UUID_REGEX = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void methodNotAllowedReturns405ProblemDetailInsteadOf500() throws Exception {
        mockMvc.perform(post("/api/v1/sample/health").header(TracingHeaders.CORRELATION_ID, "corr-405"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.correlationId").value("corr-405"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void unsupportedMediaTypeReturns415ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/test-probe/json")
                        .header(TracingHeaders.CORRELATION_ID, "corr-415")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.correlationId").value("corr-415"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void missingAndMismatchedRequestParametersReturn400ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/params").header(TracingHeaders.CORRELATION_ID, "corr-missing"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.correlationId").value("corr-missing"))
                .andExpect(jsonPath("$.timestamp").isString());

        mockMvc.perform(get("/api/v1/test-probe/params")
                        .param("count", "abc")
                        .header(TracingHeaders.CORRELATION_ID, "corr-type"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Invalid Parameter"))
                .andExpect(jsonPath("$.correlationId").value("corr-type"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void validationMalformedJsonConstraintAndNotFoundReturnExpected4xxProblemDetails() throws Exception {
        mockMvc.perform(post("/api/v1/test-probe/json")
                        .header(TracingHeaders.CORRELATION_ID, "corr-valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors.name").isString())
                .andExpect(jsonPath("$.correlationId").value("corr-valid"))
                .andExpect(jsonPath("$.timestamp").isString());

        mockMvc.perform(post("/api/v1/test-probe/json")
                        .header(TracingHeaders.CORRELATION_ID, "corr-json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed Request"))
                .andExpect(jsonPath("$.correlationId").value("corr-json"));

        mockMvc.perform(get("/api/v1/test-probe/constrained")
                        .param("limit", "0")
                        .header(TracingHeaders.CORRELATION_ID, "corr-constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors").isMap())
                .andExpect(jsonPath("$.correlationId").value("corr-constraint"));

        mockMvc.perform(get("/api/v1/does-not-exist").header(TracingHeaders.CORRELATION_ID, "corr-404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.correlationId").value("corr-404"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void unhandledExceptionReturns500WithoutLeakingInternalDetails() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/boom").header(TracingHeaders.CORRELATION_ID, "corr-500"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("An unexpected internal error occurred"))
                .andExpect(jsonPath("$.detail").value(not("secret-db-token")))
                .andExpect(jsonPath("$.correlationId").value("corr-500"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void correlationIdMdcFilterReplacesUnsafeOrMissingHeaderWithGeneratedUuid() throws Exception {
        mockMvc.perform(get("/api/v1/sample/health").header(TracingHeaders.CORRELATION_ID, "bad\r\ninjected"))
                .andExpect(status().isOk())
                .andExpect(header().string(TracingHeaders.CORRELATION_ID, matchesPattern(UUID_REGEX)));

        mockMvc.perform(get("/api/v1/sample/health"))
                .andExpect(status().isOk())
                .andExpect(header().string(TracingHeaders.CORRELATION_ID, matchesPattern(UUID_REGEX)));
    }

    @Validated
    @RestController
    @RequestMapping("/api/v1/test-probe")
    static class ProbeController {

        @PostMapping("/json")
        String postJson(@Valid @RequestBody ProbePayload payload) {
            return payload.name();
        }

        @GetMapping("/params")
        int params(@RequestParam int count) {
            return count;
        }

        @GetMapping("/constrained")
        int constrained(@RequestParam @Min(1) int limit) {
            return limit;
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("secret-db-token");
        }
    }

    record ProbePayload(@NotBlank String name) {}
}
