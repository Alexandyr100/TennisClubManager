package com.tennisclub.tennis_club_manager.geocoding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class OpenStreetMapNominatimClientTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void geocodeAddressReturnsCoordinatesAndSendsUserAgentHeader() throws IOException {
        AtomicReference<String> capturedUserAgent = new AtomicReference<>();
        AtomicReference<String> capturedQuery = new AtomicReference<>();

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/search", exchange -> {
            capturedUserAgent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
            capturedQuery.set(exchange.getRequestURI().getQuery());
            byte[] body = "[{\"lat\":\"42.6977\",\"lon\":\"23.3219\"}]".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();

        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        OpenStreetMapNominatimClient client = new OpenStreetMapNominatimClient(
                new ObjectMapper(),
                baseUrl,
                5,
                "TennisClubManager/1.2"
        );

        Optional<GeoCoordinates> result = client.geocodeAddress("бул. Витоша 1, София");

        assertTrue(result.isPresent());
        assertEquals(42.6977, result.get().latitude(), 0.0001);
        assertEquals(23.3219, result.get().longitude(), 0.0001);
        assertEquals("TennisClubManager/1.2", capturedUserAgent.get());
        assertTrue(capturedQuery.get().contains("format=json"));
        assertTrue(capturedQuery.get().contains("limit=1"));
    }

    @Test
    void geocodeAddressReturnsEmptyWhenNominatimReturnsEmptyArray() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/search", exchange -> {
            byte[] body = "[]".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();

        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        OpenStreetMapNominatimClient client = new OpenStreetMapNominatimClient(
                new ObjectMapper(),
                baseUrl,
                5,
                "TennisClubManager/1.2"
        );

        assertTrue(client.geocodeAddress("Несъществуващ адрес 999").isEmpty());
    }

    @Test
    void geocodeAddressReturnsEmptyGracefullyOnServerError() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/search", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.start();

        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        OpenStreetMapNominatimClient client = new OpenStreetMapNominatimClient(
                new ObjectMapper(),
                baseUrl,
                5,
                "TennisClubManager/1.2"
        );

        assertTrue(client.geocodeAddress("София").isEmpty());
    }

    @Test
    void geocodeAddressReturnsEmptyOnBlankInput() {
        OpenStreetMapNominatimClient client = new OpenStreetMapNominatimClient(
                new ObjectMapper(),
                "http://127.0.0.1:1",
                1,
                "TennisClubManager/1.2"
        );

        assertTrue(client.geocodeAddress("   ").isEmpty());
        assertTrue(client.geocodeAddress(null).isEmpty());
    }
}
