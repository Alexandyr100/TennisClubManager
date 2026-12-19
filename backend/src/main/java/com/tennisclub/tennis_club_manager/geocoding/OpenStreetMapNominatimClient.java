package com.tennisclub.tennis_club_manager.geocoding;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class OpenStreetMapNominatimClient implements GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(OpenStreetMapNominatimClient.class);
    static final String DEFAULT_USER_AGENT = "TennisClubManager/1.2";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final Duration timeout;
    private final String userAgent;

    public OpenStreetMapNominatimClient(
            ObjectMapper objectMapper,
            @Value("${geocoding.nominatim.base-url:https://nominatim.openstreetmap.org}") String baseUrl,
            @Value("${geocoding.nominatim.timeout-seconds:5}") long timeoutSeconds,
            @Value("${geocoding.nominatim.user-agent:" + DEFAULT_USER_AGENT + "}") String userAgent
    ) {
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.userAgent = userAgent;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();
    }

    @Override
    public Optional<GeoCoordinates> geocodeAddress(String address) {
        if (address == null || address.isBlank()) {
            return Optional.empty();
        }

        String encodedAddress = URLEncoder.encode(address.trim(), StandardCharsets.UTF_8);
        URI uri = URI.create(baseUrl + "/search?format=json&limit=1&q=" + encodedAddress);

        HttpRequest request = HttpRequest.newBuilder(uri)
                .GET()
                .timeout(timeout)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Nominatim returned HTTP {} for address geocoding", response.statusCode());
                return Optional.empty();
            }

            JsonNode root = objectMapper.readTree(response.body());
            if (!root.isArray() || root.isEmpty()) {
                return Optional.empty();
            }

            JsonNode first = root.get(0);
            JsonNode latNode = first.get("lat");
            JsonNode lonNode = first.get("lon");
            if (latNode == null || lonNode == null) {
                return Optional.empty();
            }

            double latitude = Double.parseDouble(latNode.asString());
            double longitude = Double.parseDouble(lonNode.asString());
            return Optional.of(new GeoCoordinates(latitude, longitude));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Nominatim geocoding request was interrupted", ex);
            return Optional.empty();
        } catch (IOException | IllegalArgumentException ex) {
            log.warn("Nominatim geocoding failed gracefully: {}", ex.getMessage());
            return Optional.empty();
        }
    }
}
