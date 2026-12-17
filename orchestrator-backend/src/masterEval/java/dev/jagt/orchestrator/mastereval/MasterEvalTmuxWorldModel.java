package dev.jagt.orchestrator.mastereval;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

final class MasterEvalTmuxWorldModel {

  static final String PREFIX = "jagt-master-eval";
  static final String SESSION = PREFIX + "-" + ProcessHandle.current().pid();

  private MasterEvalTmuxWorldModel() {}

  static void reapSessionsOfDeadRuns() throws IOException, InterruptedException {
    Process listing =
        new ProcessBuilder("tmux", "list-sessions", "-F", "#{session_name}")
            .redirectErrorStream(true)
            .start();
    String listed = new String(listing.getInputStream().readAllBytes(), UTF_8);
    for (String session : listed.lines().filter(MasterEvalTmuxWorldModel::ofDeadRun).toList()) {
      kill(session);
    }
  }

  static void kill(String session) throws IOException, InterruptedException {
    new ProcessBuilder("tmux", "kill-session", "-t", "=" + session)
        .start()
        .waitFor(10, TimeUnit.SECONDS);
  }

  private static boolean ofDeadRun(String session) {
    if (!session.startsWith(PREFIX + "-")) {
      return false;
    }
    String pid = session.substring(PREFIX.length() + 1).split("-", 2)[0];
    return pid.chars().allMatch(Character::isDigit) && !pid.isEmpty() && !alive(pid);
  }

  private static boolean alive(String pid) {
    try {
      return ProcessHandle.of(Long.parseLong(pid)).map(ProcessHandle::isAlive).orElse(false);
    } catch (NumberFormatException _) {
      return false;
    }
  }
}
