package com.tennisclub.tennis_club_manager.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class BrevoHttpApiClientTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void sendEmailSendsExpectedBrevoPayloadAndReturnsTrueOn201() throws IOException {
        AtomicReference<String> capturedApiKey = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/smtp/email", exchange -> {
            capturedApiKey.set(exchange.getRequestHeaders().getFirst("api-key"));
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
        });
        server.start();

        String apiUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v3/smtp/email";
        BrevoHttpApiClient client = new BrevoHttpApiClient(
                new ObjectMapper(),
                apiUrl,
                "test-brevo-key",
                "Тенис клуб",
                "no-reply@tennisclub.local",
                5
        );

        boolean sent = client.sendEmail(
                "player@example.com",
                "Иван Петров",
                "Потвърдено място",
                "<p>Здравейте</p>"
        );

        assertTrue(sent);
        assertEquals("test-brevo-key", capturedApiKey.get());
        assertTrue(capturedBody.get().contains("player@example.com"));
        assertTrue(capturedBody.get().contains("no-reply@tennisclub.local"));
        assertTrue(capturedBody.get().contains("Тенис клуб"));
        assertTrue(capturedBody.get().contains("Потвърдено място"));
    }

    @Test
    void sendEmailReturnsFalseOn503OrRateLimit() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/smtp/email", exchange -> {
            exchange.sendResponseHeaders(429, -1);
            exchange.close();
        });
        server.start();

        String apiUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v3/smtp/email";
        BrevoHttpApiClient client = new BrevoHttpApiClient(
                new ObjectMapper(),
                apiUrl,
                "test-brevo-key",
                "Тенис клуб",
                "no-reply@tennisclub.local",
                5
        );

        assertFalse(client.sendEmail("player@example.com", "Иван", "Тема", "<p>Текст</p>"));
    }

    @Test
    void sendEmailReturnsFalseWhenApiKeyIsBlank() {
        BrevoHttpApiClient client = new BrevoHttpApiClient(
                new ObjectMapper(),
                "http://127.0.0.1:1/v3/smtp/email",
                "",
                "Тенис клуб",
                "no-reply@tennisclub.local",
                5
        );

        assertFalse(client.isConfigured());
        assertFalse(client.sendEmail("player@example.com", "Иван", "Тема", "<p>Текст</p>"));
    }

    @Test
    void isConfiguredWhenApiKeyIsPresent() {
        BrevoHttpApiClient client = new BrevoHttpApiClient(
                new ObjectMapper(),
                "http://127.0.0.1:1/v3/smtp/email",
                " test-key ",
                "Тенис клуб",
                "no-reply@tennisclub.local",
                5
        );

        assertTrue(client.isConfigured());
    }
}
