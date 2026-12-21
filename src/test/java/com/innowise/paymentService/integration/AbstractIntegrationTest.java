package com.innowise.paymentService.integration;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.innowise.paymentService.repository.PaymentRepository;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

/**
 * Runs the whole application against real PostgreSQL and Kafka containers.
 * WireMock stands in for the two external HTTP services: the random number API and the Auth Service (JWKS).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ContainersConfig.class)
abstract class AbstractIntegrationTest {

    protected static final String RANDOM_NUMBER_PATH = "/integers";
    private static final String JWKS_PATH = "/.well-known/jwks.json";
    private static final RSAKey SIGNING_KEY = generateKey("test-key");

    // Shared by all test classes, because the cached Spring context keeps its port.
    protected static final WireMockServer WIRE_MOCK = new WireMockServer(options().dynamicPort());

    static {
        WIRE_MOCK.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected PaymentRepository paymentRepository;

    @DynamicPropertySource
    static void externalServices(DynamicPropertyRegistry registry) {
        registry.add("services.auth.url", WIRE_MOCK::baseUrl);
        registry.add("services.random-number.url", () -> WIRE_MOCK.baseUrl() + RANDOM_NUMBER_PATH);
        registry.add("services.random-number.read-timeout", () -> "500ms");
    }

    @BeforeEach
    void resetState() {
        paymentRepository.deleteAll();
        WIRE_MOCK.resetAll();
        WIRE_MOCK.stubFor(get(urlPathEqualTo(JWKS_PATH))
                .willReturn(okJson(new JWKSet(SIGNING_KEY.toPublicJWK()).toString())));
    }

    protected static String userToken(long userId) {
        return bearer(userId, "USER", "access", SIGNING_KEY);
    }

    protected static String adminToken(long userId) {
        return bearer(userId, "ADMIN", "access", SIGNING_KEY);
    }

    protected static String refreshToken(long userId) {
        return bearer(userId, "USER", "refresh", SIGNING_KEY);
    }

    protected static String tokenSignedWithUnknownKey(long userId) {
        return bearer(userId, "USER", "access", generateKey("test-key"));
    }

    private static String bearer(long userId, String role, String type, RSAKey key) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .claim("type", type)
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        try {
            jwt.sign(new RSASSASigner(key));
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
        return "Bearer " + jwt.serialize();
    }

    private static RSAKey generateKey(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
