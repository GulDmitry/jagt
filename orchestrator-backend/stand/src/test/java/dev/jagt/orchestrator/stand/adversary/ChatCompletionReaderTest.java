package dev.jagt.orchestrator.stand.adversary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.stand.StandFailure;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatCompletionReaderTest {

  @Test
  void answersTheTextOfTheFirstChoiceAndSendsTheModelAndThePrompt() throws Exception {
    List<String> seen = new ArrayList<>();
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/v1/chat/completions",
        exchange -> {
          seen.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          byte[] reply =
              ("{\"choices\":[{\"message\":{\"content\":\"{\\\"act\\\":\\\"DIE\\\"}\"}},"
                      + "{\"message\":{\"content\":\"second\"}}]}")
                  .getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, reply.length);
          exchange.getResponseBody().write(reply);
          exchange.close();
        });
    server.start();
    try {
      String answer =
          new ChatCompletionReader(
                  "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/", "free-model", "")
              .answer("pick one");

      assertThat(answer).isEqualTo("{\"act\":\"DIE\"}");
      assertThat(seen).singleElement().asString().contains("\"free-model\"").contains("pick one");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void sendsTheKeyAsBearerTokenOnlyWhenThereIsOne() throws Exception {
    List<String> seen = new ArrayList<>();
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/chat/completions",
        exchange -> {
          seen.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
          byte[] reply = "{\"choices\":[]}".getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, reply.length);
          exchange.getResponseBody().write(reply);
          exchange.close();
        });
    server.start();
    String endpoint = "http://127.0.0.1:" + server.getAddress().getPort();
    try {
      new ChatCompletionReader(endpoint, "m", "tkn").answer("p");
      new ChatCompletionReader(endpoint, "m", "").answer("p");

      assertThat(seen).containsExactly("Bearer tkn", "null");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void failsNamingTheStatusWhenTheEndpointRefuses() throws Exception {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/chat/completions",
        exchange -> {
          exchange.sendResponseHeaders(429, -1);
          exchange.close();
        });
    server.start();
    ChatCompletionReader reader =
        new ChatCompletionReader("http://127.0.0.1:" + server.getAddress().getPort(), "m", "");
    try {
      assertThatThrownBy(() -> reader.answer("p"))
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("429");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void takesTheKeyFromTheEnvironmentVariableItNames() {
    assertThat(ChatCompletionReader.named(new SystemHost(), "http://e", "m", "PATH").key())
        .isEqualTo(System.getenv("PATH"));
  }

  @Test
  void holdsNoKeyWhenNoVariableIsNamedOrTheNamedOneIsUnset() {
    assertThat(ChatCompletionReader.named(new SystemHost(), "http://e", "m", "").key()).isEmpty();
    assertThat(
            ChatCompletionReader.named(new SystemHost(), "http://e", "m", "JAGT_NO_SUCH_VARIABLE")
                .key())
        .isEmpty();
  }
}
