package dev.jagt.orchestrator.guard;

import dev.jagt.orchestrator.guard.check.CommandCheck;
import dev.jagt.orchestrator.guard.check.NoChangeDirDelete;
import dev.jagt.orchestrator.guard.check.NoPollLoop;
import dev.jagt.orchestrator.guard.check.NoSharedKill;
import dev.jagt.orchestrator.guard.check.NoShellWriteToTracked;
import dev.jagt.orchestrator.guard.check.ReadFirst;
import dev.jagt.orchestrator.guard.check.ReviewerReadOnly;
import dev.jagt.orchestrator.guard.tree.GitTracked;
import dev.jagt.orchestrator.guard.tree.ReadIndex;
import dev.jagt.orchestrator.guard.tree.TrackedTarget;
import dev.jagt.orchestrator.guard.tree.TreeResolver;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The contributor guards by name: the script of the same name under {@code scripts/guards} hands
 * its stdin to the guard and exits as the verdict says. {@code bash-call} is every guard of the
 * Bash event, so one JVM answers a call.
 */
public final class Guards {

  private final Path workingDirectory;
  private final Path state;

  public Guards(Path workingDirectory, Path state) {
    this.workingDirectory = workingDirectory;
    this.state = state;
  }

  /** The guard called {@code name}; {@code arguments} are what the script was given after it. */
  public Optional<CommandCheck> named(String name, List<String> arguments) {
    Map<String, Supplier<CommandCheck>> table =
        Map.of(
            "no-poll-loop", NoPollLoop::new,
            "no-shared-kill", () -> new NoSharedKill(arguments),
            "no-change-dir-delete", NoChangeDirDelete::new,
            "reviewer-read-only", ReviewerReadOnly::new,
            "no-shell-write-to-tracked", this::noShellWriteToTracked,
            "read-first", () -> new ReadFirst(new TreeResolver(), new ReadIndex(state)),
            "bash-call", () -> bashCall(arguments));
    return Optional.ofNullable(table.get(name)).map(Supplier::get);
  }

  private CommandCheck noShellWriteToTracked() {
    return new NoShellWriteToTracked(
        new TrackedTarget(workingDirectory, new GitTracked(workingDirectory)));
  }

  private CommandCheck bashCall(List<String> arguments) {
    return new BashCall(
        List.of(
            new NoPollLoop(),
            new NoSharedKill(arguments),
            new NoChangeDirDelete(),
            noShellWriteToTracked()),
        new ReviewerReadOnly());
  }
}
