package dev.jagt.orchestrator.guard.check;

import dev.jagt.orchestrator.guard.shell.Invocation;
import dev.jagt.orchestrator.guard.shell.ShellScript;
import dev.jagt.orchestrator.guard.shell.Statement;
import java.util.Set;

/** Refuses a Bash call that waits by polling: a loop whose body sleeps, or {@code watch}. */
public final class NoPollLoop implements CommandCheck {

  private static final Set<String> LOOPS = Set.of("until", "while", "for");
  private static final String REASON =
      """
      Refused: this waits by polling (a loop with sleep, or watch). A background job notifies \
      when it exits: end the turn and its notification wakes you; for a CI run use one \
      gh run watch --exit-status.\
      """;

  @Override
  public Verdict judge(String input) {
    int depth = 0;
    for (Statement statement : ShellScript.read(input)) {
      if (statement.words().isEmpty()) {
        continue;
      }
      String first = statement.words().getFirst();
      depth += LOOPS.contains(first) ? 1 : 0;
      if (polls(Invocation.of(statement), depth)) {
        return Verdict.refuse(REASON);
      }
      depth = "done".equals(first) ? Math.max(0, depth - 1) : depth;
    }
    return Verdict.pass();
  }

  private static boolean polls(Invocation invocation, int loopDepth) {
    boolean sleeping = "sleep".equals(invocation.program()) && !invocation.args().isEmpty();
    return "watch".equals(invocation.program()) || (loopDepth > 0 && sleeping);
  }
}
