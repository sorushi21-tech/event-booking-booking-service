package com.eventbooking.bookingservice.client.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Configuration
public class WebClientConfig {

    @Bean("userServiceWebClient")
    public WebClient userServiceWebClient(
            @Value("${app.event-booking-user-service.base-url}") String userServiceBaseUrl,
            @Value("${app.event-booking-user-service.timeout}") Duration timeout
    ) {
        return webClient(userServiceBaseUrl, timeout);
    }

    @Bean("eventServiceWebClient")
    public WebClient eventServiceWebClient(
            @Value("${app.event-booking-event-service.base-url}") String eventServiceBaseUrl,
            @Value("${app.event-booking-event-service.timeout}") Duration timeout
    ) {
        return webClient(eventServiceBaseUrl, timeout);
    }

    private WebClient webClient(String baseUrl, Duration timeout) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, Math.toIntExact(timeout.toMillis()))
                .responseTimeout(timeout)
                .doOnConnected(connection -> connection
                        .addHandlerLast(new ReadTimeoutHandler(timeout.toMillis(), TimeUnit.MILLISECONDS))
                        .addHandlerLast(new WriteTimeoutHandler(timeout.toMillis(), TimeUnit.MILLISECONDS)));

        return WebClient.builder()
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }
}
