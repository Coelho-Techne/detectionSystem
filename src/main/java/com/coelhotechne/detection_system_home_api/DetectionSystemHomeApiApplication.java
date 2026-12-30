package com.coelhotechne.detection_system_home_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DetectionSystemHomeApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(DetectionSystemHomeApiApplication.class, args);
	}

}
