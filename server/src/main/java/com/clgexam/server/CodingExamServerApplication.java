package com.clgexam.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CodingExamServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodingExamServerApplication.class, args);
    }
}
