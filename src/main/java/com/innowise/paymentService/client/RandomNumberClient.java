package com.innowise.paymentService.client;

import com.innowise.paymentService.exception.RandomNumberServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RandomNumberClient {

    private final RestClient restClient;
    private final String url;

    public RandomNumberClient(
            @Qualifier("randomNumberRestClient") RestClient restClient,
            @Value("${services.random-number.url}") String url
    ) {
        this.restClient = restClient;
        this.url = url;
    }

    public long getRandomNumber() {
        String body;
        try {
            body = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException exception) {
            throw new RandomNumberServiceUnavailableException(exception);
        }

        if (body == null || body.isBlank()) {
            throw new RandomNumberServiceUnavailableException("Random number service returned an empty response");
        }

        try {
            return Long.parseLong(body.trim());
        } catch (NumberFormatException exception) {
            throw new RandomNumberServiceUnavailableException("Random number service returned an invalid number");
        }
    }
}
