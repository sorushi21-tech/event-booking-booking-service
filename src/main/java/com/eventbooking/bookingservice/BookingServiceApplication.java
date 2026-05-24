package com.eventbooking.bookingservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

@SpringBootApplication
public class BookingServiceApplication {

    private static final Logger log = LoggerFactory.getLogger(BookingServiceApplication.class);

    private final Environment environment;
    private final String port;

    public BookingServiceApplication(Environment environment, @Value("${server.port}") String port) {
        this.environment = environment;
        this.port = port;
    }

    public static void main(String[] args) {
        SpringApplication.run(BookingServiceApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logStartup() {
        log.info("Service started successfully port={} activeProfiles={}", port, String.join(",", environment.getActiveProfiles()));
    }
}
