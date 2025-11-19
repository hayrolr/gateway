package com.eamrfid.tagcontrol.tcgateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Main application class for the TCGATEWAY service.
 * Enables Spring Boot, service discovery, and acts as the entry point.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class TcgatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(TcgatewayApplication.class, args);
	}

}
