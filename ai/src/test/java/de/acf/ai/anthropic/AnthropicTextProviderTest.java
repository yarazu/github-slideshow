package de.acf.ai.anthropic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.acf.ai.AiException;
import de.acf.ai.ChatMessage;
import de.acf.ai.TextRequest;
import de.acf.ai.TextResponse;
import de.acf.ai.testing.MockAnthropicServer;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests gegen einen lokalen Mock-Server – ungetestet gegen die echte API. */
class AnthropicTextProviderTest {

    private static final String KEY = "sk-ant-test-0000000000000000000000";

    private MockAnthropicServer server;

    @BeforeEach
    void start() throws Exception {
        server = new MockAnthropicServer();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private AnthropicTextProvider provider(Duration timeout) {
        return new AnthropicTextProvider(new AnthropicSettings(KEY, server.baseUrl(), "claude-opus-5-5", timeout, 0,
                "medium"));
    }

    private static TextRequest request(Map<String, Object> schema) {
        return new TextRequest("Test", "Systemanweisung", List.of(ChatMessage.user("Hallo")), 1000, schema);
    }

    @Test
    void successReturnsTextAndUsageAndSendsExpectedRequest() throws Exception {
        server.replyMessage("{\"ok\":true}", "end_turn", 123, 45);
        Map<String, Object> schema = Map.of("type", "object", "properties", Map.of("ok", Map.of("type", "boolean")),
                "required", List.of("ok"), "additionalProperties", false);
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(10))) {
            TextResponse response = provider.complete(request(schema), CancellationToken.none());
            assertThat(response.text()).isEqualTo("{\"ok\":true}");
            assertThat(response.usage().inputTokens()).isEqualTo(123);
            assertThat(response.usage().outputTokens()).isEqualTo(45);
            assertThat(response.usage().model()).isEqualTo("claude-opus-5-5");
            assertThat(response.usage().provider()).isEqualTo("anthropic");
        }
        MockAnthropicServer.Recorded recorded = server.requests().get(0);
        assertThat(recorded.method()).isEqualTo("POST");
        assertThat(recorded.path()).isEqualTo("/v1/messages");
        String auth = recorded.header("x-api-key") != null ? recorded.header("x-api-key")
                : recorded.header("Authorization");
        assertThat(auth).contains(KEY);
        assertThat(recorded.header("anthropic-version")).isNotBlank();
        JsonNode body = new ObjectMapper().readTree(recorded.body());
        assertThat(body.get("model").asText()).isEqualTo("claude-opus-5-5");
        assertThat(body.get("max_tokens").asInt()).isEqualTo(1000);
        assertThat(body.get("system").asText()).isEqualTo("Systemanweisung");
        assertThat(body.get("messages").get(0).get("role").asText()).isEqualTo("user");
        assertThat(body.at("/output_config/effort").asText()).isEqualTo("medium");
        assertThat(body.at("/output_config/format/type").asText()).isEqualTo("json_schema");
        assertThat(body.at("/output_config/format/schema/additionalProperties").asBoolean(true)).isFalse();
        assertThat(body.has("thinking")).isFalse();
    }

    @Test
    void invalidKeyIsReportedAsAuthenticationError() {
        server.replyError(401, "authentication_error", "invalid x-api-key");
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(10))) {
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .isInstanceOfSatisfying(AiException.class, e -> {
                        assertThat(e.kind()).isEqualTo(AiException.Kind.AUTHENTICATION);
                        assertThat(e.getMessage()).contains("HTTP 401").doesNotContain(KEY);
                    });
        }
    }

    @Test
    void serverRateLimitAndOverloadErrorsAreClassified() {
        server.replyError(500, "api_error", "kaputt");
        server.replyError(429, "rate_limit_error", "langsam");
        server.replyError(529, "overloaded_error", "voll");
        server.replyError(404, "not_found_error", "model: gibt-es-nicht");
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(10))) {
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .extracting(e -> ((AiException) e).kind()).isEqualTo(AiException.Kind.SERVER);
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .extracting(e -> ((AiException) e).kind()).isEqualTo(AiException.Kind.RATE_LIMIT);
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .hasMessageContaining("überlastet")
                    .extracting(e -> ((AiException) e).kind()).isEqualTo(AiException.Kind.SERVER);
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .hasMessageContaining("gibt-es-nicht")
                    .extracting(e -> ((AiException) e).kind()).isEqualTo(AiException.Kind.BAD_REQUEST);
        }
    }

    @Test
    void slowServerRunsIntoTimeout() {
        server.reply(200, MockAnthropicServer.messageJson("zu spät", "end_turn", 1, 1), 3000);
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(1))) {
            long started = System.nanoTime();
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .isInstanceOfSatisfying(AiException.class,
                            e -> assertThat(e.kind()).isEqualTo(AiException.Kind.TIMEOUT));
            assertThat((System.nanoTime() - started) / 1e9).isLessThan(2.9);
        }
    }

    @Test
    void unreachableServerIsANetworkError() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        AnthropicSettings settings = new AnthropicSettings(KEY, "http://127.0.0.1:" + port, "claude-opus-5-5",
                Duration.ofSeconds(5), 0, "medium");
        try (AnthropicTextProvider provider = new AnthropicTextProvider(settings)) {
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .isInstanceOfSatisfying(AiException.class,
                            e -> assertThat(e.kind()).isEqualTo(AiException.Kind.NETWORK));
        }
    }

    @Test
    void refusalAndTruncationCarryTheBilledUsage() {
        server.replyMessage("", "refusal", 50, 3);
        server.replyMessage("{\"halb", "max_tokens", 50, 1000);
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(10))) {
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .isInstanceOfSatisfying(AiException.class, e -> {
                        assertThat(e.kind()).isEqualTo(AiException.Kind.REFUSAL);
                        assertThat(e.response()).get().extracting(r -> r.usage().inputTokens()).isEqualTo(50L);
                    });
            assertThatThrownBy(() -> provider.complete(request(null), CancellationToken.none()))
                    .isInstanceOfSatisfying(AiException.class, e -> {
                        assertThat(e.kind()).isEqualTo(AiException.Kind.INCOMPLETE);
                        assertThat(e.response()).get().extracting(r -> r.usage().outputTokens()).isEqualTo(1000L);
                    });
        }
    }

    @Test
    void cancellationStopsWaitingImmediately() {
        server.reply(200, MockAnthropicServer.messageJson("spät", "end_turn", 1, 1), 5000);
        CancellationToken token = new CancellationToken();
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(30))) {
            new Thread(() -> {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                token.cancel();
            }).start();
            long started = System.nanoTime();
            assertThatThrownBy(() -> provider.complete(request(null), token)).isInstanceOf(CancelledException.class);
            assertThat((System.nanoTime() - started) / 1e9).isLessThan(3);
        }
    }

    @Test
    void connectionTestUsesModelsEndpoint() {
        server.replyModel("claude-opus-5-5", "Claude Opus 5.5");
        server.replyError(401, "authentication_error", "invalid x-api-key");
        try (AnthropicTextProvider provider = provider(Duration.ofSeconds(10))) {
            AnthropicTextProvider.ConnectionCheck check = provider.testConnection(CancellationToken.none());
            assertThat(check.modelId()).isEqualTo("claude-opus-5-5");
            assertThat(check.displayName()).isEqualTo("Claude Opus 5.5");
            assertThatThrownBy(() -> provider.testConnection(CancellationToken.none()))
                    .extracting(e -> ((AiException) e).kind()).isEqualTo(AiException.Kind.AUTHENTICATION);
        }
        assertThat(server.requests().get(0).method()).isEqualTo("GET");
        assertThat(server.requests().get(0).path()).isEqualTo("/v1/models/claude-opus-5-5");
    }

    @Test
    void settingsNeverPrintTheKey() {
        AnthropicSettings settings = AnthropicSettings.defaults(KEY, null);
        assertThat(settings.toString()).doesNotContain(KEY).contains("sk-ant-…0000");
        assertThat(settings.model()).isEqualTo(AnthropicSettings.DEFAULT_MODEL);
        assertThat(settings.baseUrl()).isEqualTo("https://api.anthropic.com");
    }
}
