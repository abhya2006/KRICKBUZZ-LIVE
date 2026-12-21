package com.krickbuzz.live;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class KrickbuzzApplication {

    public static void main(String[] args) {
        SpringApplication.run(KrickbuzzApplication.class, args);
    }
}
