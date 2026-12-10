package com.example.media;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Objects;

public final class MediaDeliveryService {
    private static final String BASE_URL = "https://api.infrai.cc/v1";
    private final InfraiClient client;
    private final String bucket;

    public MediaDeliveryService(InfraiClient client, String bucket) {
        this.client = Objects.requireNonNull(client);
        this.bucket = Objects.requireNonNull(bucket);
    }

    public MediaDeliveryResult deliver(MediaDeliveryRequest request) throws IOException, InterruptedException {
        client.post("/storage/bucket/create", "{\"name\":" + Json.quote(bucket) + "}");
        String fields = "{\"creator_name\":" + Json.quote(request.creatorName())
                + ",\"title\":" + Json.quote(request.title()) + "}";
        String fillBody = "{\"pdf\":\"" + Base64.getEncoder().encodeToString(request.pdfBytes())
                + "\",\"fields\":" + fields + ",\"flatten\":true}";
        String filled = client.post("/pdf/form/fill", fillBody);
        byte[] flattened = Json.dataBase64(filled);
        String archiveKey = "media/" + request.deliveryId() + "/flattened.pdf";
        String putBody = "{\"data_base64\":\"" + Base64.getEncoder().encodeToString(flattened)
                + "\",\"content_type\":\"application/pdf\",\"idempotency_key\":"
                + Json.quote(request.deliveryId()) + "}";
        client.put("/storage/object/put/" + bucket + "/" + archiveKey, putBody);
        return new MediaDeliveryResult(request.deliveryId(), archiveKey, flattened);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("usage: run-example.sh input.pdf");
        String key = System.getenv("INFRAI_API_KEY");
        String bucket = System.getenv().getOrDefault("INFRAI_BUCKET", "creator-deliveries");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        MediaDeliveryRequest request = new MediaDeliveryRequest("delivery-001", Files.readAllBytes(Path.of(args[0])), "Ava Chen", "Creator media release");
        MediaDeliveryResult result = new MediaDeliveryService(new InfraiClient(BASE_URL, key), bucket).deliver(request);
        System.out.println(result.deliveryId() + " -> " + result.archiveKey());
    }

    public record MediaDeliveryRequest(String deliveryId, byte[] pdfBytes, String creatorName, String title) {}
    public record MediaDeliveryResult(String deliveryId, String archiveKey, byte[] flattenedPdfBytes) {}

    public static final class InfraiClient {
        private final String baseUrl;
        private final String apiKey;
        private final HttpClient http = HttpClient.newHttpClient();
        public InfraiClient(String baseUrl, String apiKey) { this.baseUrl = baseUrl; this.apiKey = apiKey; }
        public String post(String path, String body) throws IOException, InterruptedException { return send("POST", path, body); }
        public String put(String path, String body) throws IOException, InterruptedException { return send("PUT", path, body); }
        private String send(String method, String path, String body) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .header("Authorization", "Bearer " + apiKey).header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (!Json.ok(envelope)) throw new IOException(Json.error(envelope));
            return envelope;
        }
    }

    static final class Json {
        static String quote(String value) { return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""; }
        static boolean ok(String json) { return json.contains("\"ok\":true"); }
        static String error(String json) { int i = json.indexOf("\"error\""); return i < 0 ? "Infrai request rejected" : json.substring(i); }
        static byte[] dataBase64(String json) {
            int i = json.indexOf("\"data_base64\":\"");
            if (i < 0) return new byte[0];
            int start = i + 15, end = json.indexOf('"', start);
            return Base64.getDecoder().decode(json.substring(start, end));
        }
    }
}
