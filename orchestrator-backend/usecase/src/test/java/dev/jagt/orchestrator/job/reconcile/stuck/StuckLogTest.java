package dev.jagt.orchestrator.job.reconcile.stuck;

import static dev.jagt.orchestrator.job.reconcile.stuck.TestStuckLogBuilder.stuckLog;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Stuck;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class StuckLogTest {

  private static final Stuck NO_SESSION = new Stuck(Stuck.Reason.NO_SESSION, "SESSION_TURN");

  @Test
  void appendsOneLineWithEveryFieldBesideTheStopsRecord(@TempDir Path root) throws IOException {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .ticket(t -> t.alias("cart"))
            .standing(
                sb -> sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, 100, null))))
            .build();

    stuckLog(root).build().recordOnce("ABC-42", task, NO_SESSION);

    assertThat(Files.readString(root.resolve("records/stuck.jsonl")))
        .isEqualTo(
            "{\"at\":1792749600000,\"task\":\"ABC-42\",\"alias\":\"cart\","
                + "\"status\":\"IN_PROGRESS\",\"since\":100,"
                + "\"ceiling\":\"SESSION_TURN\",\"reason\":\"NO_SESSION\","
                + "\"steps\":[{\"status\":\"IN_PROGRESS\",\"at\":100}]}\n");
  }

  @ParameterizedTest
  @CsvSource({"ABC-42,100,ABC-42,100,1", "ABC-42,100,ABC-42,200,2", "ABC-42,100,ABC-43,100,2"})
  void writesOnceForOneTaskStatusAndSinceAfterRestart(
      String firstTask,
      long firstSince,
      String secondTask,
      long secondSince,
      int lines,
      @TempDir Path root)
      throws IOException {
    TaskState first =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb ->
                sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, firstSince, null))))
            .build();
    TaskState second =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb ->
                sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, secondSince, null))))
            .build();

    stuckLog(root).build().recordOnce(firstTask, first, NO_SESSION);
    stuckLog(root).build().recordOnce(secondTask, second, NO_SESSION);

    assertThat(Files.readAllLines(root.resolve("records/stuck.jsonl"))).hasSize(lines);
  }

  @Test
  void carriesTheNewestTwentyStatusChanges(@TempDir Path root) throws IOException {
    List<StatusChange> changes =
        LongStream.rangeClosed(1, 22)
            .mapToObj(at -> new StatusChange(TaskStatus.IN_PROGRESS, at, null))
            .toList();
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.history(changes))
            .build();

    stuckLog(root).build().recordOnce("ABC-42", task, NO_SESSION);

    JsonNode steps =
        new JsonMapper()
            .readTree(Files.readString(root.resolve("records/stuck.jsonl")))
            .get("steps");
    assertThat(steps).hasSize(20);
    assertThat(steps.get(0).get("at").asLong()).isEqualTo(3);
    assertThat(steps.get(19).get("at").asLong()).isEqualTo(22);
  }
}
