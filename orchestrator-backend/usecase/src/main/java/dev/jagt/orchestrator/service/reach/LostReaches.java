package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The lost reaches as one line each, the rows the board's hover lists, with the tasks each one
 * holds.
 */
@Component
@RequiredArgsConstructor
public class LostReaches {

  private final Reach reach;
  private final ReachHold hold;
  private final StateService stateService;

  /** Each row on a line of its own after a newline, empty while no reach stands lost. */
  public String section() {
    Map<String, TaskState> tasks = stateService.tasks();
    return reach.standing().stream()
        .map(lost -> "\n" + row(lost, tasks))
        .collect(Collectors.joining());
  }

  private String row(ReachLost lost, Map<String, TaskState> tasks) {
    List<String> held =
        tasks.entrySet().stream()
            .filter(entry -> hold.holds(lost, entry.getValue()))
            .map(Map.Entry::getKey)
            .toList();
    return "project="
        + (lost.scope().project().isBlank() ? "-" : lost.scope().project())
        + " seam="
        + lost.driver()
        + " host="
        + lost.host()
        + " need="
        + lost.scope().need().name().toLowerCase(Locale.ROOT)
        + " cause="
        + lost.said()
        + " fix="
        + (lost.fix().isEmpty() ? "-" : String.join(" ", lost.fix()))
        + (lost.scope().variable().isBlank() ? "" : " variable=" + lost.scope().variable())
        + " holds="
        + (held.isEmpty() ? "-" : String.join(",", held));
  }
}
