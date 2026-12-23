package dev.jagt.orchestrator.job.reconcile.stuck;

import dev.jagt.orchestrator.flow.Stuck;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.journal.StopLog;
import dev.jagt.orchestrator.service.log.RollingFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Every task found stuck, one line each beside {@code state.json}, once per status and {@code
 * since}: the task's last line answers whether its standing was already written, a restart too.
 */
@Service
@Slf4j
public class StuckLog {

  private final ObjectMapper mapper;
  private final Clock clock;
  private final RollingFile file;

  public StuckLog(ObjectMapper mapper, Clock clock, RecordPaths records) {
    this.mapper = mapper;
    this.clock = clock;
    this.file = new RollingFile(records.stuck());
  }

  public void recordOnce(String taskId, TaskState task, Stuck stuck) {
    Line line = lineOf(taskId, task, stuck);
    if (standingOf(line).equals(lastStandingOf(taskId))) {
      return;
    }
    try {
      file.append(mapper.writeValueAsString(line) + "\n");
    } catch (IOException | JacksonException e) {
      log.atWarn()
          .setMessage("stuck not recorded")
          .addKeyValue("file", file.path())
          .addKeyValue("task", taskId)
          .addKeyValue("cause", e.toString())
          .log();
    }
  }

  private Line lineOf(String taskId, TaskState task, Stuck stuck) {
    return new Line(
        clock.millis(),
        taskId,
        task.ticket().alias(),
        task.standing().status(),
        task.standing().statusSince(),
        stuck.ceiling(),
        stuck.reason(),
        task.standing().history());
  }

  private static String standingOf(Line line) {
    return line.status() + "@" + line.since();
  }

  private String lastStandingOf(String taskId) {
    Path path = file.path();
    if (!Files.isRegularFile(path)) {
      return "";
    }
    try {
      return Files.readAllLines(path).reversed().stream()
          .map(this::parsed)
          .flatMap(Optional::stream)
          .filter(node -> taskId.equals(node.path("task").asString("")))
          .findFirst()
          .map(node -> node.path("status").asString("") + "@" + node.path("since").asLong(0))
          .orElse("");
    } catch (IOException e) {
      log.atWarn()
          .setMessage("stuck read failed")
          .addKeyValue("file", path)
          .addKeyValue("cause", e.toString())
          .log();
      return "";
    }
  }

  private Optional<JsonNode> parsed(String line) {
    try {
      return Optional.of(mapper.readTree(line));
    } catch (JacksonException e) {
      log.atDebug()
          .setMessage("stuck line skipped")
          .addKeyValue("file", file.path())
          .addKeyValue("cause", e.toString())
          .log();
      return Optional.empty();
    }
  }

  public record Line(
      long at,
      String task,
      @Nullable String alias,
      TaskStatus status,
      long since,
      String ceiling,
      Stuck.Reason reason,
      List<StatusChange> steps) {

    public Line {
      steps = steps.subList(Math.max(0, steps.size() - StopLog.Steps.MAX), steps.size());
    }
  }
}
