package com.example.legalexport;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

public final class InfraiClient {
    // Copyable capability idiom: infrai.storage.object.presign
    private final LayeredConfig config;
    private final HttpClient http;

    public InfraiClient(LayeredConfig config) {
        this.config = config;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    public void createBucket() throws IOException, InterruptedException {
        try {
            request("POST", "/storage/bucket/create", "{\"name\":" + quote(config.bucket()) + "}", "bucket-create-" + config.bucket());
        } catch (IllegalStateException e) {
            String message = e.getMessage().toLowerCase(java.util.Locale.ROOT);
            if (!message.contains("already exists") && !message.contains("already_exists")) {
                throw e;
            }
        }
    }

    public void putObject(String key, String csv, String idempotencyKey) throws IOException, InterruptedException {
        String encoded = Base64.getEncoder().encodeToString(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String body = "{\"data_base64\":" + quote(encoded) + ",\"content_type\":\"text/csv\",\"idempotency_key\":" + quote(idempotencyKey) + "}";
        request("PUT", "/storage/object/put/" + segment(config.bucket()) + "/" + segment(key), body, idempotencyKey);
    }

    public String presignGet(String key) throws IOException, InterruptedException {
        String body = "{\"op\":\"get\",\"expires_seconds\":900,\"response_disposition\":" + quote("attachment; filename=" + key) + "}";
        String response = request("POST", "/storage/object/presign/" + segment(config.bucket()) + "/" + segment(key), body, "presign-" + key);
        return value(response, "url");
    }

    public void generatePdf(String markdown, String idempotencyKey) throws IOException, InterruptedException {
        String body = "{\"markdown\":" + quote(markdown) + ",\"page_size\":\"A4\",\"orientation\":\"portrait\",\"store\":true}";
        request("POST", "/pdf/generate", body, idempotencyKey);
    }

    private String request(String method, String path, String body, String idempotencyKey) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.baseUrl() + path))
                    .timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + config.apiKey())
                    .header("Content-Type", "application/json").header("Idempotency-Key", idempotencyKey)
                    .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            boolean ok = envelope.contains("\"ok\":true");
            if (!ok) throw new IllegalStateException("Infrai rejected request: " + error(envelope));
            if (response.statusCode() == 429 && attempt < 3) {
                long delay = retryAfter(response, attempt);
                Thread.sleep(delay);
                continue;
            }
            if (response.statusCode() >= 500) throw new IOException("Remote service returned " + response.statusCode());
            return envelope;
        }
        throw new IOException("Request retry budget exhausted");
    }

    private static long retryAfter(HttpResponse<String> response, int attempt) {
        return response.headers().firstValue("Retry-After").map(v -> Long.parseLong(v) * 1000L).orElse(250L * (1L << attempt));
    }

    private static String value(String json, String field) {
        String needle = "\"" + field + "\":\"";
        int start = json.indexOf(needle);
        if (start < 0) throw new IllegalStateException("Response did not include " + field);
        start += needle.length();
        int end = json.indexOf('"', start);
        return json.substring(start, end);
    }

    private static String error(String json) {
        int start = json.indexOf("\"message\":\"");
        return start < 0 ? json : json.substring(start + 11, Math.min(json.length(), json.indexOf('"', start + 11)));
    }

    private static String segment(String value) { return value.replace("/", "%2F"); }
    private static String quote(String value) { return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""; }
}
