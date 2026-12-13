package com.innowise.paymentService.client;

import com.innowise.paymentService.exception.RandomNumberServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RandomNumberClientTest {

    private static final String URL = "http://random.test/integers";

    private MockRestServiceServer server;
    private RandomNumberClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RandomNumberClient(builder.build(), URL);
    }

    @Test
    void getRandomNumber_parsesPlainTextResponse() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("42\n", MediaType.TEXT_PLAIN));

        assertThat(client.getRandomNumber()).isEqualTo(42L);
        server.verify();
    }

    @Test
    void getRandomNumber_whenServerFails_throwsUnavailable() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.getRandomNumber())
                .isInstanceOf(RandomNumberServiceUnavailableException.class);
    }

    @Test
    void getRandomNumber_whenResponseIsNotNumber_throwsUnavailable() {
        server.expect(requestTo(URL)).andRespond(withSuccess("oops", MediaType.TEXT_PLAIN));

        assertThatThrownBy(() -> client.getRandomNumber())
                .isInstanceOf(RandomNumberServiceUnavailableException.class);
    }

    @Test
    void getRandomNumber_whenResponseIsEmpty_throwsUnavailable() {
        server.expect(requestTo(URL)).andRespond(withSuccess("", MediaType.TEXT_PLAIN));

        assertThatThrownBy(() -> client.getRandomNumber())
                .isInstanceOf(RandomNumberServiceUnavailableException.class);
    }
}
