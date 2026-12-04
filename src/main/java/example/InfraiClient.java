package example;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class InfraiClient {
    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl;
    private final String apiKey;

    public InfraiClient(String baseUrl, String apiKey) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    public String request(String method, String path, String body, String idempotencyKey)
            throws IOException, InterruptedException {
        int attempt = 0;
        while (true) {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json");
            if (idempotencyKey != null) builder.header("Idempotency-Key", idempotencyKey);
            HttpRequest.BodyPublisher publisher = body == null
                    ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
            builder.method(method, publisher);
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            String json = response.body();
            boolean ok = JsonEnvelope.ok(json);
            if (response.statusCode() == 429 && attempt < 3) {
                long wait = retryAfter(response, attempt);
                Thread.sleep(wait);
                attempt++;
                continue;
            }
            if (!ok) throw new InfraiException(json, response.statusCode());
            if (response.statusCode() >= 500) throw new IOException("Infrai transport failure: " + response.statusCode());
            return json;
        }
    }

    private long retryAfter(HttpResponse<String> response, int attempt) {
        try { return Long.parseLong(response.headers().firstValue("Retry-After").orElse("0")) * 1000L; }
        catch (NumberFormatException ignored) { return (long) Math.pow(2, attempt) * 250L; }
    }

    private static String jsonString(String value) {
        StringBuilder escaped = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': escaped.append("\\\""); break;
                case '\\': escaped.append("\\\\"); break;
                case '\b': escaped.append("\\b"); break;
                case '\f': escaped.append("\\f"); break;
                case '\n': escaped.append("\\n"); break;
                case '\r': escaped.append("\\r"); break;
                case '\t': escaped.append("\\t"); break;
                default:
                    if (c < 0x20) escaped.append(String.format("\\u%04x", (int) c));
                    else escaped.append(c);
            }
        }
        return escaped.append('"').toString();
    }

    public String cronCreate(String expression, String task, String key) throws Exception {
        return request("POST", "/v1/cron/create", "{\"cron_expr\":" + jsonString(expression) + ",\"task\":" + jsonString(task) + "}", key);
    }
    public String queuePublish(String queue, String payload, String key) throws Exception {
        return request("POST", "/v1/queue/publish", "{\"queue\":" + jsonString(queue) + ",\"payload\":" + jsonString(payload) + "}", key);
    }
    public String queueConsume(String queue, int max, int visibility) throws Exception {
        return request("POST", "/v1/queue/consume", "{\"queue\":" + jsonString(queue) + ",\"max_messages\":" + max + ",\"visibility_timeout\":" + visibility + "}", null);
    }
    public String queueAck(String queue, String messageId) throws Exception {
        return request("POST", "/v1/queue/ack", "{\"queue\":" + jsonString(queue) + ",\"message_id\":" + jsonString(messageId) + "}", null);
    }
    public String dlq(String queue) throws Exception { return request("GET", "/v1/queue/dlq/list/" + queue, null, null); }
    public String capture(String exceptionPayload) throws Exception { return request("POST", "/v1/errors/capture", exceptionPayload, null); }
    public String errorGroups() throws Exception { return request("GET", "/v1/errors/groups", null, null); }
}
