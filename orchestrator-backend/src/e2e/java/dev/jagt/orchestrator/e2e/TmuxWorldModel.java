package dev.jagt.orchestrator.e2e;

import dev.jagt.orchestrator.adapter.host.Executables;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;

final class TmuxWorldModel {

  private static final String TMUX_PREFIX = "jagt-e2e-";

  static final String TMUX_SESSION = TMUX_PREFIX + ProcessHandle.current().pid();

  private TmuxWorldModel() {}

  static void killTmuxSessions(String tmuxCommand) {
    String listed = run(tmuxCommand, "list-sessions", "-F", "#{session_name}");
    for (String session :
        (listed == null ? "" : listed).lines().filter(TmuxWorldModel::ownOrOrphaned).toList()) {
      run(tmuxCommand, "kill-session", "-t", "=" + session);
    }
  }

  private static boolean ownOrOrphaned(String session) {
    if (!session.startsWith(TMUX_PREFIX)) {
      return false;
    }
    String pid = session.substring(TMUX_PREFIX.length()).split("-", 2)[0];
    try {
      return ProcessHandle.of(Long.parseLong(pid))
          .map(handle -> !handle.isAlive() || handle.pid() == ProcessHandle.current().pid())
          .orElse(true);
    } catch (NumberFormatException _) {
      return false;
    }
  }

  static List<String> tmuxSessions(String tmuxCommand) {
    String listed = run(tmuxCommand, "list-sessions", "-F", "#{session_name}");
    if (listed == null) {
      throw new IllegalStateException(
          "tmux sessions could not be read from '"
              + tmuxCommand
              + "' (resolved to "
              + Executables.resolve(tmuxCommand)
              + "): not runnable, refused, or the"
              + " wait was interrupted. No session can be asserted from that.");
    }
    return own(listed);
  }

  private static List<String> own(String listed) {
    return listed.lines().filter(name -> name.startsWith(TMUX_SESSION)).toList();
  }

  private static @Nullable String run(String command, String... args) {
    List<String> full = new ArrayList<>(List.of(Executables.resolve(command)));
    full.addAll(List.of(args));
    try {
      Path output = Files.createTempFile("tmux-output", ".txt");
      try {
        Process process =
            new ProcessBuilder(full)
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
          process.descendants().forEach(ProcessHandle::destroyForcibly);
          process.destroyForcibly();
          return null;
        }
        return process.exitValue() == 0 ? Files.readString(output) : null;
      } finally {
        Files.deleteIfExists(output);
      }
    } catch (IOException _) {
      return null;
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return null;
    }
  }
}
