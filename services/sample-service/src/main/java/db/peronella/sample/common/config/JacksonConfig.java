package db.peronella.sample.common.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;

/**
 * Service-wide Jackson 3 ({@code tools.jackson}) serialization defaults.
 *
 * <p>Uses {@link JsonMapperBuilderCustomizer} so Spring Boot retains its auto-configured modules
 * instead of replacing the {@code JsonMapper} bean. Disabling numeric timestamps guarantees every
 * {@code Instant} serializes as ISO-8601 UTC strings, and {@code NON_NULL} omits absent optional
 * fields without breaking RFC 7807 {@code ProblemDetail} payloads.
 */
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

    @Bean
    JsonMapperBuilderCustomizer jsonMapperBuilderCustomizer() {
        return builder -> builder.disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
                .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_NULL));
    }
}
