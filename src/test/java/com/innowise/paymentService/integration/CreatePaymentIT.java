package com.innowise.paymentService.integration;

import com.github.tomakehurst.wiremock.http.Fault;
import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every test uses its own order id. It is the Kafka message key, so a test reads only its own events.
 */
class CreatePaymentIT extends AbstractIntegrationTest {

    private static final long USER_ID = 7L;

    @Autowired
    private KafkaContainer kafka;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.kafka.topics.payment-events}")
    private String topic;

    @Test
    void evenRandomNumber_savesSuccessfulPaymentAndSendsEvent() throws Exception {
        randomNumberApiReturns("42\n");

        createPayment(101L, "49.99")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(101))
                .andExpect(jsonPath("$.userId").value(USER_ID))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.paymentAmount").value(49.99));

        WIRE_MOCK.verify(1, getRequestedFor(urlPathEqualTo(RANDOM_NUMBER_PATH)));
        Payment saved = singleSavedPayment();
        assertThat(saved.getOrderId()).isEqualTo(101L);
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(saved.getPaymentAmount()).isEqualByComparingTo("49.99");

        List<ConsumerRecord<String, String>> events = readEvents(101L);
        assertThat(events).hasSize(1);
        // Order Service has its own event class, so the message must not carry Java type headers.
        assertThat(events.getFirst().headers().lastHeader("__TypeId__")).isNull();
        JsonNode event = objectMapper.readTree(events.getFirst().value());
        assertThat(event.get("eventType").asString()).isEqualTo("CREATE_PAYMENT");
        assertThat(event.get("paymentId").asString()).isEqualTo(saved.getId());
        assertThat(event.get("orderId").asLong()).isEqualTo(101L);
        assertThat(event.get("userId").asLong()).isEqualTo(USER_ID);
        assertThat(event.get("status").asString()).isEqualTo("SUCCESS");
        assertThat(event.get("paymentAmount").decimalValue()).isEqualByComparingTo("49.99");
        assertThat(Instant.parse(event.get("timestamp").asString())).isNotNull();
    }

    @Test
    void oddRandomNumber_savesFailedPaymentAndSendsEvent() throws Exception {
        randomNumberApiReturns("7\n");

        createPayment(102L, "10.00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("FAILED"));

        assertThat(singleSavedPayment().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(readEventStatuses(102L)).containsExactly("FAILED");
    }

    @Test
    void locationHeader_leadsToCreatedPayment() throws Exception {
        randomNumberApiReturns("42");

        String location = createPayment(108L, "10.00")
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        mockMvc.perform(request(HttpMethod.GET, URI.create(location))
                        .header(HttpHeaders.AUTHORIZATION, userToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(108));
        mockMvc.perform(request(HttpMethod.GET, URI.create(location))
                        .header(HttpHeaders.AUTHORIZATION, userToken(USER_ID + 1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void kafkaIsDown_paymentIsCreatedAndEventIsSentLater() throws Exception {
        randomNumberApiReturns("42");
        kafka.getDockerClient().pauseContainerCmd(kafka.getContainerId()).exec();
        try {
            Instant start = Instant.now();
            createPayment(109L, "10.00").andExpect(status().isCreated());

            assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(5));
            assertThat(singleSavedPayment().getEventSent()).isFalse();
        } finally {
            kafka.getDockerClient().unpauseContainerCmd(kafka.getContainerId()).exec();
        }

        await().atMost(Duration.ofSeconds(60))
                .untilAsserted(() -> assertThat(singleSavedPayment().getEventSent()).isTrue());
        assertThat(readEventStatuses(109L)).contains("SUCCESS");
    }

    @Test
    void randomNumberApiReturnsError_nothingIsSavedOrSent() throws Exception {
        WIRE_MOCK.stubFor(get(urlPathEqualTo(RANDOM_NUMBER_PATH)).willReturn(serverError()));

        createPayment(103L, "10.00").andExpect(status().isServiceUnavailable());

        assertThat(paymentRepository.count()).isZero();
        assertOnlyNextPaymentSendsEvent(103L);
    }

    @Test
    void randomNumberApiIsTooSlow_returns503() throws Exception {
        WIRE_MOCK.stubFor(get(urlPathEqualTo(RANDOM_NUMBER_PATH)).willReturn(ok("42").withFixedDelay(2000)));

        createPayment(104L, "10.00").andExpect(status().isServiceUnavailable());

        assertThat(paymentRepository.count()).isZero();
    }

    @Test
    void randomNumberApiDropsConnection_returns503() throws Exception {
        WIRE_MOCK.stubFor(get(urlPathEqualTo(RANDOM_NUMBER_PATH))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        createPayment(105L, "10.00").andExpect(status().isServiceUnavailable());

        assertThat(paymentRepository.count()).isZero();
    }

    @Test
    void randomNumberApiReturnsText_returns503() throws Exception {
        randomNumberApiReturns("Error: quota exceeded");

        createPayment(106L, "10.00").andExpect(status().isServiceUnavailable());

        assertThat(paymentRepository.count()).isZero();
    }

    @Test
    void invalidBody_returns400WithoutCallingRandomNumberApi() throws Exception {
        createPayment(107L, "-5").andExpect(status().isBadRequest());

        WIRE_MOCK.verify(0, getRequestedFor(urlPathEqualTo(RANDOM_NUMBER_PATH)));
        assertThat(paymentRepository.count()).isZero();
    }

    private void randomNumberApiReturns(String body) {
        WIRE_MOCK.stubFor(get(urlPathEqualTo(RANDOM_NUMBER_PATH))
                .willReturn(ok(body).withHeader(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE)));
    }

    private ResultActions createPayment(long orderId, String amount) throws Exception {
        return mockMvc.perform(post("/api/payments")
                .header(HttpHeaders.AUTHORIZATION, userToken(USER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"orderId": %d, "paymentAmount": %s}
                        """.formatted(orderId, amount)));
    }

    private Payment singleSavedPayment() {
        List<Payment> payments = paymentRepository.findAll();
        assertThat(payments).hasSize(1);
        return payments.getFirst();
    }

    /**
     * Proves that a rejected payment sent no event without waiting for a timeout:
     * messages with one key keep their order, so an unwanted event would come before the next one.
     */
    private void assertOnlyNextPaymentSendsEvent(long orderId) throws Exception {
        randomNumberApiReturns("42");
        createPayment(orderId, "10.00").andExpect(status().isCreated());
        assertThat(readEventStatuses(orderId)).containsExactly("SUCCESS");
    }

    private List<String> readEventStatuses(long orderId) {
        return readEvents(orderId).stream()
                .map(event -> objectMapper.readTree(event.value()).get("status").asString())
                .toList();
    }

    /** Reads the topic from the beginning until an event with the given key arrives. */
    private List<ConsumerRecord<String, String>> readEvents(long orderId) {
        Map<String, Object> properties = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        List<ConsumerRecord<String, String>> events = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(properties)) {
            List<TopicPartition> partitions = consumer.partitionsFor(topic).stream()
                    .map(partition -> new TopicPartition(partition.topic(), partition.partition()))
                    .toList();
            consumer.assign(partitions);
            consumer.seekToBeginning(partitions);

            Instant deadline = Instant.now().plusSeconds(10);
            while (events.isEmpty() && Instant.now().isBefore(deadline)) {
                consumer.poll(Duration.ofMillis(200)).forEach(event -> {
                    if (String.valueOf(orderId).equals(event.key())) {
                        events.add(event);
                    }
                });
            }
        }
        return events;
    }
}
