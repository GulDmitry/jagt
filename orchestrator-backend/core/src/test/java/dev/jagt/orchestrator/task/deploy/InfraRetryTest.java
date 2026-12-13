package dev.jagt.orchestrator.task.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.review.RoundTrail;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class InfraRetryTest {

  @Test
  void recordArmedBeforeItNamedItsProjectReadsAsBlank() throws Exception {
    InfraRetry old =
        new JsonMapper()
            .readValue(
                "{\"at\":1000,\"pipelineUrl\":\"https://host.invalid/p/1\","
                    + "\"jobs\":\"unit-tests\",\"reason\":\"runner_system_failure\","
                    + "\"sent\":false,\"attempt\":1,\"of\":3}",
                InfraRetry.class);

    assertThat(old.project()).isEmpty();
  }

  @Test
  void countsNoRetrySentAtTheInstantOfTheLift() {
    List<InfraRetry> retries =
        List.of(
            new InfraRetry(
                1_000,
                "shop",
                "https://host.invalid/p/1",
                "unit-tests",
                "runner_system_failure",
                true,
                1,
                3),
            new InfraRetry(
                2_000,
                "shop",
                "https://host.invalid/p/1",
                "unit-tests",
                "runner_system_failure",
                true,
                2,
                3));

    assertThat(InfraRetry.sentSince(retries, RoundTrail.liftedAt(1_000)))
        .extracting(InfraRetry::at)
        .containsExactly(2_000L);
  }
}
