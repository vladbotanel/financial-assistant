package com.financialassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FinancialAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(FinancialAssistantApplication.class, args);
	}

}
