package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class JobSchedulerStatusJsonTest {

  @Test
  void keepsTheLastRunFactsAtTheTopLevelBesideTheSummaryForTheBoard() {
    JobScheduler.Status status =
        new JobScheduler.Status(
            "sweep",
            "your own job",
            null,
            new JobScheduler.Status.Last(1_000L, "disk full", "3 stale"),
            2_000L,
            false,
            "housekeeping",
            "0 0 7 * * *");

    JsonNode json = new JsonMapper().valueToTree(status);

    assertThat(json.path("lastStartedAt").asLong()).isEqualTo(1_000L);
    assertThat(json.path("lastError").asString()).isEqualTo("disk full");
    assertThat(json.path("summary").asString()).isEqualTo("3 stale");
    assertThat(json.path("cron").asString()).isEqualTo("0 0 7 * * *");
    assertThat(json.has("last")).isFalse();
  }
}
