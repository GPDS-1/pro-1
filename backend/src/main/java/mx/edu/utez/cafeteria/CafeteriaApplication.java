package mx.edu.utez.cafeteria;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class CafeteriaApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeteriaApplication.class, args);
    }
}
