package com.secureshare.scanner;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

public class VirusTotalClient {

    private static final String VT_API_URL = "https://www.virustotal.com/api/v3/files/";
    private final String apiKey;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public VirusTotalClient() {
        this.apiKey = System.getenv("VIRUSTOTAL_API_KEY");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public boolean isMalicious(byte[] fileBytes, LambdaLogger logger) throws Exception {
        if (apiKey == null || apiKey.isBlank()) {
            logger.log("OSTRZEŻENIE: Brak klucza VIRUSTOTAL_API_KEY. Pomijam sprawdzanie zewnętrzne.\n");
            return false;
        }

        String sha256 = calculateSha256(fileBytes);
        logger.log("Sprawdzanie hasha SHA-256 w VirusTotal: " + sha256 + "\n");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(VT_API_URL + sha256))
                .header("x-apikey", apiKey)
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 404) {
            logger.log("VirusTotal: Plik nieznany w bazie sygnatur (404). Uznano za czysty.\n");
            return false;
        }

        if (response.statusCode() != 200) {
            throw new RuntimeException("Błąd komunikacji z VirusTotal API. Kod HTTP: " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        int maliciousCount = root.path("data")
                .path("attributes")
                .path("last_analysis_stats")
                .path("malicious")
                .asInt(0);

        logger.log("VirusTotal wynik (malicious): " + maliciousCount + "\n");
        return maliciousCount > 0;
    }

    private String calculateSha256(byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(data);
        return HexFormat.of().formatHex(hash);
    }
}