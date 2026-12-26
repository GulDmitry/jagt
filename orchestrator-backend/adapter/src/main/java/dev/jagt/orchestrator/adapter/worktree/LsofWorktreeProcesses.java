package dev.jagt.orchestrator.adapter.worktree;

import dev.jagt.orchestrator.adapter.host.ProcessTable;
import dev.jagt.orchestrator.adapter.host.RunningProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeProcesses;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class LsofWorktreeProcesses implements WorktreeProcesses {

  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  private final Processes processRunner;

  /** Command NEVER reaped: see {@link #reapable}. */
  private static final String VIEWER_COMMAND = "tmux";

  /**
   * An LSP plugin typically starts its server DETACHED, so it orphans and outlives the session that
   * spawned it.
   */
  @Override
  public void reap(Path worktree) {
    try {
      reapOrThrow(worktree);
    } catch (IllegalStateException | NumberFormatException e) {
      // Hygiene, not state: a missing `lsof` or a refused kill must never stop the removal.
      log.atWarn()
          .setMessage("worktree process reap failed")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "removed anyway")
          .log();
    }
  }

  private void reapOrThrow(Path worktree) {
    // cwd-under-worktree is the precise selector: a daemon left alive repopulates the directory
    // after
    // it is deleted.
    var lsof = processRunner.run(null, TIMEOUT, ProcessTable.workingDirectories());
    // lsof reports the REAL path (macOS /var -> /private/var), so canonicalize or the comparison
    // silently
    // misses. A dir already gone has nothing to reap, so the plain absolute path will do.
    String target;
    try {
      target = worktree.toRealPath().toString();
    } catch (IOException _) {
      target = worktree.toAbsolutePath().normalize().toString();
    }
    List<Reapable> reaped = reapable(lsof.stdout(), target);
    if (reaped.isEmpty()) {
      return;
    }
    // A child may hold another cwd, and once its parent dies it is orphaned beyond finding.
    List<ProcessHandle> doomed =
        reaped.stream()
            .flatMap(r -> RunningProcesses.handle(Long.parseLong(r.pid())).stream())
            .flatMap(handle -> Stream.concat(Stream.of(handle), handle.descendants()))
            .distinct()
            .toList();
    doomed.forEach(ProcessHandle::destroyForcibly);
    log.atInfo()
        .setMessage("worktree processes reaped")
        .addKeyValue("path", worktree)
        .addKeyValue("processes", doomed.size())
        .addKeyValue(
            "cmd",
            OneLine.clipped(String.join(",", reaped.stream().map(Reapable::command).toList())))
        .log();
  }

  /**
   * {@code lsof -d cwd -Fpcn} emits {@code p<pid>}, {@code c<command>}, then {@code n<cwd>}, so the
   * command is known by the time the cwd arrives. tmux is spared: a viewer runs {@code tmux attach}
   * with its cwd under a worktree, and the ONE shared server hosts every agent, so a {@code kill
   * -9} takes them all down.
   */
  static List<Reapable> reapable(String lsofOutput, String target) {
    return Arrays.stream(lsofOutput.split("(?m)^(?=p)"))
        .filter(block -> block.startsWith("p"))
        .flatMap(block -> reapableIn(block.lines().toList(), target).stream())
        .toList();
  }

  private static Optional<Reapable> reapableIn(List<String> lines, String target) {
    String pid = lines.getFirst().substring(1);
    @Nullable String command =
        lines.stream()
            .filter(line -> line.startsWith("c"))
            .map(line -> line.substring(1))
            .reduce((_, later) -> later)
            .orElse(null);
    if (VIEWER_COMMAND.equals(command)) {
      return Optional.empty();
    }
    return lines.stream()
        .filter(line -> line.startsWith("n"))
        .map(line -> line.substring(1))
        .filter(cwd -> cwd.equals(target) || cwd.startsWith(target + "/"))
        .findFirst()
        .map(cwd -> new Reapable(pid, command, cwd));
  }

  record Reapable(String pid, @Nullable String command, String cwd) {}
}
