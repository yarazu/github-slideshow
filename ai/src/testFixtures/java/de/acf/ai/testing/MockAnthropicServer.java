package de.acf.ai.testing;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Lokaler HTTP-Server, der die Anthropic-API nachbildet (nur für Tests). Antworten werden
 * vorab eingereiht; jede Anfrage wird mit Methode, Pfad, Kopfzeilen und Inhalt aufgezeichnet.
 * Antwortformate laut https://platform.claude.com/docs/en/api/messages und
 * https://platform.claude.com/docs/en/api/errors.
 */
public final class MockAnthropicServer implements AutoCloseable {

    /** Eine aufgezeichnete Anfrage. */
    public record Recorded(String method, String path, Map<String, List<String>> headers, String body) {

        public String header(String name) {
            for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                if (e.getKey().equalsIgnoreCase(name)) {
                    return e.getValue().isEmpty() ? null : e.getValue().get(0);
                }
            }
            return null;
        }
    }

    private record Reply(int status, String body, long delayMillis) {
    }

    private final HttpServer server;
    private final Deque<Reply> replies = new ArrayDeque<>();
    private final List<Recorded> requests = new ArrayList<>();

    public MockAnthropicServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", this::handle);
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Antwort auf {@code POST /v1/messages} mit Text und Verbrauch. */
    public MockAnthropicServer replyMessage(String text, String stopReason, long inputTokens, long outputTokens) {
        return reply(200, messageJson(text, stopReason, inputTokens, outputTokens), 0);
    }

    public MockAnthropicServer replyError(int status, String type, String message) {
        return reply(status, """
                {"type":"error","error":{"type":"%s","message":"%s"},"request_id":"req_test"}"""
                .formatted(type, message), 0);
    }

    /** Antwort auf {@code GET /v1/models/{id}}. */
    public MockAnthropicServer replyModel(String id, String displayName) {
        return reply(200, """
                {"type":"model","id":"%s","display_name":"%s","created_at":"2026-01-01T00:00:00Z"}"""
                .formatted(id, displayName), 0);
    }

    public synchronized MockAnthropicServer reply(int status, String body, long delayMillis) {
        replies.addLast(new Reply(status, body, delayMillis));
        return this;
    }

    public synchronized List<Recorded> requests() {
        return List.copyOf(requests);
    }

    public static String messageJson(String text, String stopReason, long inputTokens, long outputTokens) {
        return """
                {"id":"msg_test","type":"message","role":"assistant","model":"claude-opus-5-5",
                 "content":[{"type":"text","text":%s}],
                 "stop_reason":"%s","stop_sequence":null,
                 "usage":{"input_tokens":%d,"output_tokens":%d,"cache_creation_input_tokens":0,
                          "cache_read_input_tokens":0}}"""
                .formatted(jsonString(text), stopReason, inputTokens, outputTokens);
    }

    public static String jsonString(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Reply reply;
        synchronized (this) {
            requests.add(new Recorded(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                    Map.copyOf(exchange.getRequestHeaders()), body));
            reply = replies.pollFirst();
        }
        if (reply == null) {
            reply = new Reply(500, """
                    {"type":"error","error":{"type":"api_error","message":"keine Antwort vorbereitet"}}""", 0);
        }
        if (reply.delayMillis() > 0) {
            try {
                Thread.sleep(reply.delayMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.getResponseHeaders().add("request-id", "req_test");
        try {
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        } catch (IOException e) {
            // Client hat die Verbindung bereits geschlossen (z. B. Zeitüberschreitung)
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
