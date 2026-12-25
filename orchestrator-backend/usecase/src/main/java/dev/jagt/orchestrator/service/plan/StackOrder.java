package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.plan.Probe;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Refuses a probe that runs inside a stack no earlier probe of its repository started. */
@Service
@RequiredArgsConstructor
public class StackOrder {

  private static final String FIELD = "plan.md probes";

  private final WorktreeContainers containers;

  public List<Violation> violationsIn(List<Probe> probes) {
    List<Violation> violations = new ArrayList<>();
    for (int at = 0; at < probes.size(); at++) {
      Probe probe = probes.get(at);
      if (enters(probe) && !startedBefore(probes.subList(0, at), probe)) {
        violations.add(refusal(probe));
      }
    }
    return violations;
  }

  private boolean enters(Probe probe) {
    return probe.kind() == Probe.Kind.COMMAND && containers.enters(probe.words());
  }

  private boolean startedBefore(List<Probe> earlier, Probe probe) {
    return earlier.stream()
        .anyMatch(each ->
            each.kind() == Probe.Kind.COMMAND
                && Objects.equals(each.repo(), probe.repo())
                && containers.starts(each.words()));
  }

  private Violation refusal(Probe probe) {
    String repo = probe.repo() == null ? "" : " repo=" + probe.repo();
    return new Violation(
        FIELD,
        "`"
            + probe
            + "` runs inside a stack no earlier probe started; probes run one by one with no"
            + " shell, so list `command"
            + repo
            + " "
            + containers.startCommand().orElse("<the command that starts it>")
            + "` before it");
  }
}
