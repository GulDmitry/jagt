package dev.jagt.orchestrator.job.reconcile.exhausted;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.role.HeaderChips;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The one head mark for every task a step's spent policy stopped; its hover names each. */
@Component
@RequiredArgsConstructor
class ExhaustedChips implements HeaderChips {

  private final StateService state;

  @Override
  public List<HeaderChip> chips() {
    Map<String, TaskStop> stuck = new TreeMap<>();
    state
        .tasks()
        .forEach((id, task) -> {
          TaskStop stop = task.work().stop();
          if (ExhaustedRows.markedAndStopped(task)) {
            stuck.put(id, Objects.requireNonNull(stop));
          }
        });
    if (stuck.isEmpty()) {
      return List.of();
    }
    String detail =
        String.join(
            "\n",
            stuck.entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue().reading())
                .toList());
    long since = stuck.values().stream().mapToLong(TaskStop::at).min().orElseThrow();
    return List.of(new HeaderChip("tasks-stuck", null, Kind.BAD, since, detail));
  }
}
