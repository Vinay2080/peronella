package db.peronella.sample.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    OpenAPI sampleServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Sample Service API")
                        .version("v1")
                        .description("Peronella sample microservice API"));
    }
}
