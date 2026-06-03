package com.buendia.event_driven_consumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EventDrivenConsumerApplication {

	public static void main(String[] args) {
		SpringApplication.run(EventDrivenConsumerApplication.class, args);
	}
}
