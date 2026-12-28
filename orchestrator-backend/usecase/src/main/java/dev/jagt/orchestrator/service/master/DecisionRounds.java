package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.text.ListTail;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** The settled rounds and answers kept in a task's worktree. */
final class DecisionRounds {

  private DecisionRounds() {}

  static List<SettledRound> earlier(SettledRounds before, long round) {
    return before.rounds().stream().filter(then -> then.round() != round).toList();
  }

  static Set<FindingIdentity> seen(List<SettledRound> earlier, List<RoleFinding> findings) {
    Set<FindingIdentity> seen =
        earlier.stream().flatMap(then -> then.settled().stream()).collect(Collectors.toSet());
    return findings.stream()
        .map(RoleFinding::identity)
        .filter(seen::contains)
        .collect(Collectors.toSet());
  }

  static <T> List<T> last(List<T> all) {
    return new ArrayList<>(ListTail.last(all, MasterDecisions.KEPT));
  }

  static SettledRounds read(TaskState task) {
    return JagtJson.read(
            JagtJson.in(String.valueOf(task.placement().worktreePath()), MasterDecisions.STORED),
            SettledRounds.class)
        .orElse(SettledRounds.NONE);
  }

  static Writing write(TaskState task, SettledRounds rounds) {
    return JagtJson.write(
        JagtJson.in(String.valueOf(task.placement().worktreePath()), MasterDecisions.STORED),
        rounds);
  }
}
