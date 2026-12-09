package db.peronella.matching;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class MatchingServiceApplication {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    static void main(String[] args) {
        SpringApplication.run(MatchingServiceApplication.class, args);
    }

    /** Ensures JVM timezone is UTC before Spring/Hibernate initialize during tests and boot. */
    public static class TimeZoneInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext applicationContext) {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        }
    }
}
