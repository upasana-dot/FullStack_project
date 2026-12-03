package com.teamup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TeamUpApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeamUpApplication.class, args);
    }
}

