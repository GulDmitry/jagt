package dev.jagt.orchestrator.adapter.assistant.reach;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Reads the model ids an OpenAI-compatible endpoint lists. */
@Component
@RequiredArgsConstructor
public class ServedModels {

  private static final int SUCCESS_CLASS = 2;
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

  private final HttpClient http;
  private final Environment environment;
  private final JsonMapper mapper = new JsonMapper();

  /** Empty where the endpoint did not answer a list. */
  Optional<List<String>> served(String endpoint, String apiKeyEnv) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(URI.create(endpoint.replaceAll("/+$", "") + "/models"))
            .timeout(REQUEST_TIMEOUT)
            .GET();
    String key = apiKeyEnv.isEmpty() ? "" : environment.getProperty(apiKeyEnv, "");
    if (!key.isEmpty()) {
      builder.header("Authorization", "Bearer " + key);
    }
    HttpRequest request = builder.build();
    try {
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() / 100 != SUCCESS_CLASS) {
        return Optional.empty();
      }
      return Optional.of(
          mapper
              .readTree(response.body())
              .path("data")
              .valueStream()
              .map(entry -> entry.path("id").asString(""))
              .toList());
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return Optional.empty();
    } catch (IOException | JacksonException _) {
      return Optional.empty();
    }
  }
}
