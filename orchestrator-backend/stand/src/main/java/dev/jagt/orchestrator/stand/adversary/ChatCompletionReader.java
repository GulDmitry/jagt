package dev.jagt.orchestrator.stand.adversary;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.stand.StandFailure;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** One chat completion at {@code endpoint}, answered by the text of its first choice. */
public record ChatCompletionReader(String endpoint, String model, String key)
    implements AdversarialSession.Reader {

  private static final ObjectMapper JSON = JsonMapper.builder().build();
  private static final int SUCCESS_CLASS = 2;
  private static final Duration LIMIT = Duration.ofMinutes(10);

  /** The key is what the environment variable {@code keyEnv} holds, blank when it names none. */
  public static ChatCompletionReader named(
      HostMachine host, String endpoint, String model, String keyEnv) {
    return new ChatCompletionReader(
        endpoint, model, keyEnv.isBlank() ? "" : host.env(keyEnv).orElse(""));
  }

  @Override
  public String answer(String prompt) throws IOException, InterruptedException {
    ObjectNode body = JSON.createObjectNode().put("model", model).put("temperature", 0);
    body.putArray("messages").addObject().put("role", "user").put("content", prompt);
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create(endpoint.replaceAll("/+$", "") + "/chat/completions"))
            .timeout(LIMIT)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
    if (!key.isBlank()) {
      request.header("Authorization", "Bearer " + key);
    }
    try (HttpClient http = HttpClient.newHttpClient()) {
      HttpResponse<String> response =
          http.send(request.build(), HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() / 100 != SUCCESS_CLASS) {
        throw new StandFailure("the adversary's model answered http " + response.statusCode());
      }
      return JSON.readTree(response.body())
          .path("choices")
          .path(0)
          .path("message")
          .path("content")
          .asString("");
    }
  }
}
