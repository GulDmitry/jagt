package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.adapter.agent.opencode.OpenCodeProperties;
import dev.jagt.orchestrator.config.LocalModelProperties;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression(
    "'${orchestrator.opencode.endpoint:}' != '' or '${orchestrator.assistant.local.endpoint:}' !="
        + " ''")
@RequiredArgsConstructor
public class LocalModelReach implements BackgroundJob {

  private final OpenCodeProperties opencode;
  private final LocalModelProperties local;
  private final Reach reach;
  private final ServedModels models;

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
  public JobOutcome run() {
    read("opencode", opencode.endpoint(), opencode.model(), opencode.apiKeyEnv());
    read("assistant.local", local.endpoint(), local.model(), local.apiKeyEnv());
    return JobOutcome.ran();
  }

  private void read(String driver, String endpoint, String model, String apiKeyEnv) {
    if (endpoint.isEmpty()) {
      return;
    }
    Optional<List<String>> served = models.served(endpoint, apiKeyEnv);
    if (served.isEmpty()) {
      reach.lost(new ReachLost(driver, endpoint, List.of(), driver + " cannot reach " + endpoint));
    } else if (served.get().contains(model)) {
      reach.reached(driver, endpoint);
    } else {
      reach.lost(new ReachLost(driver, endpoint, List.of(), endpoint + " does not serve " + model));
    }
  }
}
