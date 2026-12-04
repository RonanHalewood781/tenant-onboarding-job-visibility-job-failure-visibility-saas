package example;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

public final class InfraiClientTest {
    public static void main(String[] args) throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/retry", exchange -> {
            int status = calls.incrementAndGet() <= 3 ? 429 : 200;
            byte[] body = (status == 429 ? "{\"ok\":false}" : "{\"ok\":true}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Retry-After", "0");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/exhausted", exchange -> {
            calls.incrementAndGet();
            byte[] body = "{\"ok\":false}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Retry-After", "0");
            exchange.sendResponseHeaders(429, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/envelope", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            InfraiClient client = new InfraiClient("http://127.0.0.1:" + server.getAddress().getPort(), "test");
            String[] errors = {
                "{\"ok\" : false}",
                "{\"data\":{\"ok\":true},\"ok\":\n false}",
                "{\"o\\u006b\":false}"
            };
            for (String body : errors) {
                try {
                    client.request("POST", "/envelope", body, null);
                    throw new AssertionError("Expected envelope error: " + body);
                } catch (InfraiException expected) {
                    assert expected.status == 200;
                    assert expected.getMessage().equals(body);
                }
            }
            String success = "{\"ok\": true,\"data\":{\"ok\":false},\"items\":[null,1.2e-3,\"escaped\\\"\"]}";
            assert client.request("POST", "/envelope", success, null).equals(success);
            for (String body : new String[]{"{\"data\":{\"ok\":true}}", "{\"ok\":\"false\"}",
                    "{\"ok\":true} trailing", "{\"ok\":true,}", "[]", "{\"ok\":true,\"n\":01}"}) {
                try {
                    client.request("POST", "/envelope", body, null);
                    throw new AssertionError("Expected invalid envelope: " + body);
                } catch (java.io.IOException expected) {
                    assert expected.getMessage().equals("Invalid Infrai response");
                }
            }
            assert client.request("GET", "/retry", null, null).equals("{\"ok\":true}");
            assert calls.get() == 4;
            calls.set(0);
            try {
                client.request("GET", "/exhausted", null, null);
                throw new AssertionError("Expected exhausted retry error");
            } catch (InfraiException expected) {
                assert expected.status == 429;
                assert calls.get() == 4;
            }
        } finally {
            server.stop(0);
        }
        RecordingClient client = new RecordingClient();
        String input = "a\"\\\n\r\t\b\f\u0001中文";
        String quoted = "\"a\\\"\\\\\\n\\r\\t\\b\\f\\u0001中文\"";
        client.cronCreate(input, input, "key");
        assert client.body.equals("{\"cron_expr\":" + quoted + ",\"task\":" + quoted + "}");
        client.queuePublish(input, input, "key");
        assert client.body.equals("{\"queue\":" + quoted + ",\"payload\":" + quoted + "}");
        client.queueConsume(input, 2, 30);
        assert client.body.equals("{\"queue\":" + quoted + ",\"max_messages\":2,\"visibility_timeout\":30}");
        client.queueAck(input, input);
        assert client.body.equals("{\"queue\":" + quoted + ",\"message_id\":" + quoted + "}");
        System.out.println("Infrai client regression tests passed");
    }
    private static final class RecordingClient extends InfraiClient {
        String body;
        RecordingClient() { super("http://localhost", "test"); }
        @Override public String request(String method, String path, String body, String key) {
            this.body = body;
            return "{\"ok\":true}";
        }
    }
}
