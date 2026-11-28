package com.rescatto;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RescattoApplication {

	public static void main(String[] args) {
		SpringApplication.run(RescattoApplication.class, args);
	}

}
