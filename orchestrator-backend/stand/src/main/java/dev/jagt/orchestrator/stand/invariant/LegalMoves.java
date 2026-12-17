package dev.jagt.orchestrator.stand.invariant;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

public final class LegalMoves {

  private static final List<Facts> EVERY_FACT =
      IntStream.range(0, 128).mapToObj(LegalMoves::factsFor).toList();

  private final FlowRules rules;
  private final ReportRules reports;

  public LegalMoves(FlowRules rules, ReportRules reports) {
    this.rules = rules;
    this.reports = reports;
  }

  private static Facts factsFor(int bits) {
    return Facts.defaults()
        .withDelivery(
            Facts.Delivery.defaults()
                .withHasReviewRequest(bit(bits, 0))
                .withLiveDeploy(bit(bits, 1))
                .withChecksGreen(bit(bits, 6)))
        .withHold(Facts.Hold.defaults().withAgentLive(() -> bit(bits, 2)).withStopped(bit(bits, 4)))
        .withWorkspace(
            Facts.Workspace.defaults()
                .withGitStateChanged(bit(bits, 3))
                .withRepoRequested(bit(bits, 5)));
  }

  public boolean allows(TaskStatus from, TaskStatus to) {
    return from == to || byAction(from, to) || byReport(from, to) || ReportLandings.ticks(from, to);
  }

  public boolean reaches(TaskStatus from, TaskStatus to) {
    Set<TaskStatus> seen = EnumSet.of(from);
    Deque<TaskStatus> open = new ArrayDeque<>(seen);
    while (!open.isEmpty()) {
      TaskStatus at = open.pop();
      for (TaskStatus next : TaskStatus.values()) {
        if (allows(at, next) && seen.add(next)) {
          open.push(next);
        }
      }
    }
    return seen.contains(to);
  }

  private boolean byAction(TaskStatus from, TaskStatus to) {
    for (TaskAction action : TaskAction.values()) {
      boolean allowed = EVERY_FACT.stream().anyMatch(facts -> rules.allows(from, action, facts));
      for (Outcome.Kind kind : Outcome.Kind.values()) {
        if (allowed && rules.next(from, action, kind).equals(Optional.of(to))) {
          return true;
        }
      }
    }
    return false;
  }

  private boolean byReport(TaskStatus from, TaskStatus to) {
    for (TaskStatus reported : TaskStatus.values()) {
      boolean accepted = reports.refusedReport(from, reported).isEmpty();
      if (accepted
          && (reports.reported(from, reported, false) == to
              || reports.reported(from, reported, true) == to)) {
        return true;
      }
    }
    return false;
  }

  private static boolean bit(int bits, int index) {
    return (bits >> index & 1) == 1;
  }
}
