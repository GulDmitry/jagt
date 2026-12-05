package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import dev.jagt.orchestrator.config.LocalModelProperties;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class OpenAiCompatibleModelTest {

  private static final String SCHEMA = "{\"type\":\"object\",\"required\":[\"command\"]}";
  private final UsageTracker usageTracker = mock(UsageTracker.class);
  private final AtomicReference<String> sent = new AtomicReference<>();
  private final AtomicReference<String> authorization = new AtomicReference<>("");
  private int status = 200;
  private String reply = "{}";
  private volatile CountDownLatch gate = new CountDownLatch(0);
  private HttpServer server;
  private OpenAiCompatibleModel model;

  @BeforeEach
  void listen() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    HttpHandler noted =
        exchange -> {
          sent.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          authorization.set(
              Objects.requireNonNullElse(
                  exchange.getRequestHeaders().getFirst("Authorization"), ""));
        };
    HttpHandler answered =
        exchange -> {
          try (exchange) {
            gate.await();
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
          } catch (InterruptedException | IOException _) {
            Thread.currentThread().interrupt();
          }
        };
    server.createContext(
        "/v1/chat/completions",
        exchange -> {
          noted.handle(exchange);
          answered.handle(exchange);
        });
    server.start();
    model =
        new OpenAiCompatibleModel(
            LocalModelProperties.off()
                .withEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                .withModel("qwen")
                .withTimeout(Duration.ofSeconds(5)),
            usageTracker,
            HttpClient.newHttpClient(),
            new MockEnvironment());
  }

  @AfterEach
  void stop() {
    gate.countDown();
    server.stop(0);
  }

  @Test
  void answersWithTheObjectTheServerReturnsAndBooksItsTokens() throws IOException {
    reply =
        "{\"choices\":[{\"message\":{\"content\":\"{\\\"command\\\":\\\"ship\\\"}\"}}],"
            + "\"usage\":{\"prompt_tokens\":120,\"completion_tokens\":9}}";

    var answer = model.ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(answer.facts().orElseThrow().path("command").asString("")).isEqualTo("ship");
    verify(usageTracker).record(AssistantCallKind.COMMAND_MAP, TokenUsage.ofCall(120, 0, 9, 0));
  }

  @Test
  void sendsTheSchemaAsTheResponseFormatAndTheConfiguredModel() throws IOException {
    reply = "{\"choices\":[{\"message\":{\"content\":\"{}\"}}]}";

    model.ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(sent.get())
        .contains("\"model\":\"qwen\"")
        .contains("\"type\":\"json_schema\"")
        .contains("\"required\":[\"command\"]")
        .contains("map this");
  }

  @Test
  void failsWithoutAnswerWhereTheServerAnswersAnError() throws IOException {
    status = 500;
    reply = "boom";

    var answer = model.ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEqualTo("http 500");
  }

  @Test
  void failsWithoutAnswerWhereTheContentIsNotAnObject() throws IOException {
    reply = "{\"choices\":[{\"message\":{\"content\":\"[1]\"}}]}";

    var answer = model.ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEqualTo("content is not an object");
  }

  @Test
  void failsWithinTheTimeoutWhereTheServerOutlastsIt() throws IOException {
    gate = new CountDownLatch(1);
    long begun = System.nanoTime();

    var answer =
        new OpenAiCompatibleModel(
                LocalModelProperties.off()
                    .withEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                    .withModel("qwen")
                    .withTimeout(Duration.ofSeconds(1)),
                usageTracker,
                HttpClient.newHttpClient(),
                new MockEnvironment())
            .ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(answer.facts()).isEmpty();
    assertThat(Duration.ofNanos(System.nanoTime() - begun)).isLessThan(Duration.ofSeconds(2));
  }

  @Test
  void failsWithoutAnswerWhereNothingListens() throws IOException {
    server.stop(0);

    var answer = model.ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.usage()).isEqualTo(TokenUsage.NONE);
  }

  @Test
  void keyedEndpointIsAskedWithTheKeyItsVariableHoldsAsBearerToken() {
    new OpenAiCompatibleModel(
            new LocalModelProperties(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "qwen",
                Duration.ofSeconds(5),
                List.of(),
                "ABC_KEY"),
            usageTracker,
            HttpClient.newHttpClient(),
            new MockEnvironment().withProperty("ABC_KEY", "k-42"))
        .ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(authorization.get()).isEqualTo("Bearer k-42");
  }

  @Test
  void keylessEndpointIsAskedWithNoAuthorization() {
    new OpenAiCompatibleModel(
            LocalModelProperties.off()
                .withEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                .withModel("qwen"),
            usageTracker,
            HttpClient.newHttpClient(),
            new MockEnvironment().withProperty("ABC_KEY", "k-42"))
        .ask("map this", SCHEMA, "command mapping", AssistantCallKind.COMMAND_MAP);

    assertThat(authorization.get()).isEmpty();
  }
}
