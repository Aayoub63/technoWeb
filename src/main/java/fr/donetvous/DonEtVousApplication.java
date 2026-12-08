package fr.donetvous;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DonEtVousApplication {

    public static void main(String[] args) {
        SpringApplication.run(DonEtVousApplication.class, args);
    }
}
