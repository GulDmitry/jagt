package dev.jagt.orchestrator.guard.check;

import dev.jagt.orchestrator.guard.write.ShellWrites;
import java.util.function.Predicate;

/**
 * Refuses a Bash call that writes a file the repository tracks: Edit and Write are the writers, so
 * the read-first guard sees the change. An untracked target passes.
 */
public final class NoShellWriteToTracked implements CommandCheck {

  private final Predicate<String> tracked;

  public NoShellWriteToTracked(Predicate<String> tracked) {
    this.tracked = tracked;
  }

  @Override
  public Verdict judge(String input) {
    return ShellWrites.of(input).stream()
        .map(ShellWrites.Write::target)
        .filter(target -> target != null && tracked.test(target))
        .findFirst()
        .map(NoShellWriteToTracked::refusal)
        .orElseGet(Verdict::pass);
  }

  private static Verdict refusal(String target) {
    return Verdict.refuse(
        "Refused: `"
            + target
            + "` is a tracked file; change it with Edit or Write, never through the shell"
            + " (the read-first guard sees only those).");
  }
}
