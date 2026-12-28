package dev.jagt.orchestrator.job.merged;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.RequestsOwed;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.SequencedMap;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Records the request the host holds from a handed-back task's pushed branch where jagt recorded
 * none, so a request a session opened by any tool and never named is still followed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UnrecordedRequests {

  private final StateService stateService;
  private final RequestsOwed owed;
  private final Clock clock;

  public void record(String taskId, TaskState task) {
    if (!owed.owes(task.standing().status())) {
      return;
    }
    SequencedMap<String, String> found = new LinkedHashMap<>();
    owed.read(task, taskId, Set.of())
        .forEach((project, reading) -> {
          if (reading instanceof Reading.Read<String>(String url) && !url.isBlank()) {
            found.put(project, url);
          }
        });
    if (!found.isEmpty()) {
      linked(taskId, found);
    }
  }

  private void linked(String taskId, SequencedMap<String, String> found) {
    long now = clock.millis();
    stateService.reduce(
        taskId,
        (reducer, current) -> {
          SequencedMap<String, String> still = stillUnrecorded(current, found);
          return still.isEmpty()
              ? current
              : reducer
                  .hosts()
                  .requestLinked(current, still, still.sequencedValues().getFirst(), false, now);
        });
    found.forEach((project, url) ->
        log.atInfo()
            .setMessage("request found")
            .addKeyValue("task", taskId)
            .addKeyValue("project", project)
            .addKeyValue("url", url)
            .addKeyValue("by", "branch")
            .log());
  }

  private static SequencedMap<String, String> stillUnrecorded(
      TaskState current, SequencedMap<String, String> found) {
    SequencedMap<String, String> still = new LinkedHashMap<>(found);
    current.repos().stream()
        .filter(TaskRepo::hasReviewRequest)
        .forEach(repo -> still.remove(repo.project()));
    return still;
  }
}
