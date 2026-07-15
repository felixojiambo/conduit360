package com.conduit360.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.conduit360")
public class Conduit360Application {
	public static void main(String[] args) {
		SpringApplication.run(Conduit360Application.class, args);
	}
}