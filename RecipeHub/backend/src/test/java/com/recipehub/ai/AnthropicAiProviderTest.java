package com.recipehub.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipehub.config.AppProperties;
import com.recipehub.recipe.DietaryTag;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Exercises the real Anthropic SDK client against a local fake HTTP server, so request building,
 * structured-output parsing and error handling are tested without a real API key or network access.
 */
class AnthropicAiProviderTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private HttpServer server;
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> apiKeyHeader = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String responseBody = "";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            apiKeyHeader.set(exchange.getRequestHeaders().getFirst("x-api-key"));
            byte[] out = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.getResponseHeaders().add("retry-after", "0");
            exchange.sendResponseHeaders(status, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private AnthropicAiProvider provider() {
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        AppProperties props = new AppProperties(
                new AppProperties.Jwt("x".repeat(40), Duration.ofMinutes(15), Duration.ofDays(7), "recipehub"),
                new AppProperties.Cookies(false, "Lax"), new AppProperties.Cors(List.of("http://localhost")),
                new AppProperties.Uploads("/tmp", 1024 * 1024), new AppProperties.RateLimit(false, 1, 1, 1),
                new AppProperties.Seed(false, null),
                new AppProperties.Ai(true, "anthropic", "claude-test-model", "test-key-123", base,
                        Duration.ofSeconds(5), 2000, 2000));
        return new AnthropicAiProvider(props);
    }

    private static String messageWithText(String text, String stopReason) throws IOException {
        return JSON.writeValueAsString(Map.of(
                "id", "msg_test", "type", "message", "role", "assistant", "model", "claude-test-model",
                "content", List.of(Map.of("type", "text", "text", text)),
                "stop_reason", stopReason,
                "usage", Map.of("input_tokens", 10, "output_tokens", 20)));
    }

    private static AiDtos.SuggestRequest request() {
        return new AiDtos.SuggestRequest(AiDtos.Mode.INGREDIENTS, List.of("eggs", "spinach"), Set.of(DietaryTag.VEGETARIAN),
                20, null, null, 2, "no mushrooms please", AiDtos.Engine.AUTO);
    }

    @Test
    void sendsStructuredRequestAndParsesValidatedRecipes() throws Exception {
        Map<String, Object> idea = new java.util.LinkedHashMap<>();
        idea.put("title", "Spinach Frittata");
        idea.put("description", "Quick and green.");
        idea.put("cuisine", "ITALIAN");
        idea.put("category", "BREAKFAST");
        idea.put("difficulty", "EASY");
        idea.put("prepMinutes", 5);
        idea.put("cookMinutes", 12);
        idea.put("servings", 2);
        idea.put("dietaryTags", List.of("VEGETARIAN", "GLUTEN_FREE"));
        idea.put("ingredients", List.of(Map.of("name", "eggs", "quantity", 4, "unit", ""),
                Map.of("name", "spinach", "quantity", 100, "unit", "g")));
        idea.put("instructions", List.of("Whisk eggs.", "Wilt spinach, add eggs and cook gently."));
        String ideas = JSON.writeValueAsString(Map.of("recipes", List.of(idea)));
        responseBody = messageWithText(ideas, "end_turn");

        var result = provider().suggest(request(), List.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).title()).isEqualTo("Spinach Frittata");
        assertThat(result.get(0).dietaryTags()).contains(DietaryTag.VEGETARIAN);
        assertThat(result.get(0).ingredients().get(1).unit()).isEqualTo("g");

        JsonNode sent = JSON.readTree(requestBody.get());
        assertThat(apiKeyHeader.get()).isEqualTo("test-key-123");
        assertThat(sent.get("model").asText()).isEqualTo("claude-test-model");
        assertThat(sent.at("/output_config/format/type").asText()).isEqualTo("json_schema");
        assertThat(sent.get("system").asText()).contains("user_notes");
        assertThat(sent.at("/messages/0/content").toString()).contains("eggs, spinach").contains("<user_notes>");
    }

    @Test
    void rateLimitIsReportedAsUnavailableNotFaked() {
        status = 429;
        responseBody = "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"slow down\"}}";
        assertThatThrownBy(() -> provider().suggest(request(), List.of()))
                .isInstanceOf(AiUnavailableException.class).hasMessageContaining("quota");
    }

    @Test
    void badApiKeyIsReportedWithoutLeakingDetails() {
        status = 401;
        responseBody = "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"invalid x-api-key\"}}";
        assertThatThrownBy(() -> provider().suggest(request(), List.of()))
                .isInstanceOf(AiUnavailableException.class).hasMessageNotContaining("x-api-key");
    }

    @Test
    void serverErrorsAndRefusalsAreUnavailable() throws Exception {
        status = 500;
        responseBody = "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"boom\"}}";
        assertThatThrownBy(() -> provider().suggest(request(), List.of())).isInstanceOf(AiUnavailableException.class);

        status = 200;
        responseBody = messageWithText("{\"recipes\":[]}", "refusal");
        assertThatThrownBy(() -> provider().suggest(request(), List.of()))
                .isInstanceOf(AiUnavailableException.class).hasMessageContaining("declined");
    }

    @Test
    void malformedJsonFromTheModelIsRejected() throws Exception {
        responseBody = messageWithText("this is not json", "end_turn");
        assertThatThrownBy(() -> provider().suggest(request(), List.of())).isInstanceOf(AiUnavailableException.class);
    }
}
