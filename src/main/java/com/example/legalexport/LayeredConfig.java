package com.example.legalexport;

public final class LayeredConfig {
    private final String apiKey;
    private final String baseUrl;
    private final String bucket;

    private LayeredConfig(String apiKey, String baseUrl, String bucket) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.bucket = bucket;
    }

    public static LayeredConfig fromEnvironment() {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("INFRAI_API_KEY is required");
        }
        String bucket = System.getenv().getOrDefault("INFRAI_BUCKET", "legal-matter-exports");
        if (bucket.isBlank()) {
            throw new IllegalStateException("INFRAI_BUCKET must not be blank");
        }
        return new LayeredConfig(key, "https://api.infrai.cc/v1", bucket);
    }

    public String apiKey() { return apiKey; }
    public String baseUrl() { return baseUrl; }
    public String bucket() { return bucket; }
}
