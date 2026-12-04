package dev.jagt.orchestrator.config;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.time.Duration;
import java.util.List;
import lombok.With;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "orchestrator.assistant.local")
public record LocalModelProperties(
    @With String endpoint,
    @With String model,
    @With Duration timeout,
    @With List<AssistantCallKind> kinds,
    String apiKeyEnv) {

  public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(20);

  public LocalModelProperties {
    endpoint = endpoint == null ? "" : endpoint.strip();
    model = model == null ? "" : model.strip();
    timeout =
        timeout == null || timeout.isNegative() || timeout.isZero() ? DEFAULT_TIMEOUT : timeout;
    kinds = kinds == null ? List.of(AssistantCallKind.COMMAND_MAP) : List.copyOf(kinds);
    apiKeyEnv = apiKeyEnv == null ? "" : apiKeyEnv.strip();
  }

  public boolean on() {
    return !endpoint.isEmpty();
  }

  public boolean serves(AssistantCallKind kind) {
    return on() && kinds.contains(kind);
  }

  public static LocalModelProperties off() {
    return new LocalModelProperties(
        "", "", DEFAULT_TIMEOUT, List.of(AssistantCallKind.COMMAND_MAP), "");
  }
}
