package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.adapter.agent.opencode.OpenCodeProperties;
import dev.jagt.orchestrator.config.LocalModelProperties;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnExpression(
    "'${orchestrator.opencode.endpoint:}' != '' or '${orchestrator.assistant.local.endpoint:}' !="
        + " ''")
@RequiredArgsConstructor
public class LocalModelReach implements BackgroundJob {

  private static final int SUCCESS_CLASS = 2;
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

  private final OpenCodeProperties opencode;
  private final LocalModelProperties local;
  private final Reach reach;
  private final HttpClient http;
  private final Environment environment;
  private final JsonMapper mapper = new JsonMapper();

  @Override
  public String id() {
    return "local-model-reach";
  }

  @Override
  public String describe() {
    return "reads whether each local model endpoint answers and serves its model";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public void run() {
    read("opencode", opencode.endpoint(), opencode.model(), opencode.apiKeyEnv());
    read("assistant.local", local.endpoint(), local.model(), local.apiKeyEnv());
  }

  private void read(String driver, String endpoint, String model, String apiKeyEnv) {
    if (endpoint.isEmpty()) {
      return;
    }
    Optional<List<String>> served = served(endpoint, apiKeyEnv);
    if (served.isEmpty()) {
      reach.lost(new ReachLost(driver, endpoint, List.of(), driver + " cannot reach " + endpoint));
    } else if (served.get().contains(model)) {
      reach.reached(driver, endpoint);
    } else {
      reach.lost(new ReachLost(driver, endpoint, List.of(), endpoint + " does not serve " + model));
    }
  }

  private Optional<List<String>> served(String endpoint, String apiKeyEnv) {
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
