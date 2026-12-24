package dev.jagt.orchestrator.service.journal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class StopLogTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      nullValues = "NIL",
      textBlock =
          """
          STALLED | NIL    | {"at":100,"task":"ABC-42","alias":"cart","trigger":"STALLED","status":"CI_POLLING","evidence":"3 rounds","steps":{"history":[],"trail":[]}}
          BUDGET  | budget | {"at":100,"task":"ABC-42","alias":"cart","trigger":"BUDGET","reason":"budget","status":"CI_POLLING","evidence":"3 rounds","steps":{"history":[],"trail":[]}}
          """)
  @Tag("scenario:task-stops/a-stop-or-a-stuck-task-is-logged")
  void appendsOneLineWithEveryFieldBesideTheStateFile(
      String trigger, String reason, String line, @TempDir Path root) throws IOException {
    StopLog log =
        new StopLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths());

    log.record(
        new StopLog.Stop(
            100,
            "ABC-42",
            "cart",
            trigger,
            reason,
            TaskStatus.CI_POLLING,
            "3 rounds",
            new StopLog.Steps(List.of(), List.of())));

    assertThat(Files.readString(root.resolve("records/stops.jsonl"))).isEqualTo(line + "\n");
  }

  @Test
  void carriesTheNewestTwentyStepsOfHistoryAndTrailNewestLast(@TempDir Path root)
      throws IOException {
    StopLog log =
        new StopLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths());
    List<StatusChange> history =
        LongStream.rangeClosed(1, 22)
            .mapToObj(at -> new StatusChange(TaskStatus.IN_PROGRESS, at, null))
            .toList();
    List<RoundTrail.Round> trail =
        LongStream.rangeClosed(1, 22)
            .mapToObj(at -> new RoundTrail.Round(at, 1, "d", RoundKey.stored("")))
            .toList();

    log.record(
        new StopLog.Stop(
            100,
            "ABC-42",
            "cart",
            "ROUNDS",
            null,
            TaskStatus.IN_PROGRESS,
            "x",
            new StopLog.Steps(history, trail)));

    JsonNode steps =
        new JsonMapper()
            .readTree(Files.readString(root.resolve("records/stops.jsonl")))
            .get("steps");
    assertThat(steps.get("history")).hasSize(20);
    assertThat(steps.get("history").get(0).get("at").asLong()).isEqualTo(3);
    assertThat(steps.get("history").get(19).get("at").asLong()).isEqualTo(22);
    assertThat(steps.get("trail")).hasSize(20);
    assertThat(steps.get("trail").get(19).get("at").asLong()).isEqualTo(22);
  }
}
