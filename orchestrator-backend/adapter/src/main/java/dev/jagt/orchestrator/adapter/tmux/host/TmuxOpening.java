package dev.jagt.orchestrator.adapter.tmux.host;

import dev.jagt.orchestrator.adapter.terminal.ExitedWindow;
import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Window creation, replacement, selection and session setup for tmux roles. */
@Service
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public final class TmuxOpening {

  private static final String SHOWN_NAME = "#{=/10/…:window_name}";

  private static final String WINDOW_FORMAT =
      "#I:" + SHOWN_NAME + "#{?#{@jagt_alias}, (#{@jagt_alias}),}#F";

  private static final String WINDOW_OPTIONS =
      "set-option -w window-status-format \""
          + WINDOW_FORMAT
          + "\" ; set-option -w window-status-current-format \""
          + WINDOW_FORMAT
          + "\" ; set-option -w window-status-current-style \"bg=colour160,fg=colour231,bold\"";

  private final TmuxSessions sessions;

  void select(String windowId) {
    sessions
        .processes()
        .run(null, TmuxSessions.TIMEOUT, sessions.tmux("select-window", "-t", windowId))
        .expectSuccess("tmux select-window " + windowId);
  }

  void ensureViewer(String session, String dedicatedTitle) {
    var clients =
        sessions
            .processes()
            .run(
                null,
                TmuxSessions.TIMEOUT,
                sessions.tmux("list-clients", "-t", "=" + session, "-F", "#{client_control_mode}"));
    if (clients.exitCode() == 0 && clients.stdout().lines().anyMatch("0"::equals)) {
      return;
    }
    sessions
        .terminal()
        .openViewer(
            sessions.tmux("attach", "-t", session),
            dedicatedTitle,
            sessions.environment().viewerDir());
  }

  String openReplaced(String session, String dedicatedTitle, String name, Path cwd, String line) {
    ensureSession(session);
    boolean wasInFront =
        sessions.reads().lines(session, "#{window_active} #{window_name}").contains("1 " + name);
    closeWindows(session, name);
    String windowId = newWindow(session, name, cwd, sessions.environment().prefix(cwd) + line);
    if (wasInFront) {
      select(windowId);
    }
    return windowId;
  }

  String openShown(String session, String dedicatedTitle, String name, Path cwd, String line) {
    ensureSession(session);
    boolean wasInFront =
        sessions.reads().lines(session, "#{window_active} #{window_name}").contains("1 " + name);
    closeWindows(session, name);
    String windowId = newWindow(session, name, cwd, line);
    if (wasInFront) {
      select(windowId);
    }
    ensureViewer(session, dedicatedTitle);
    return windowId;
  }

  int closeWindows(String session, String taskId) {
    List<String> ids =
        sessions.reads().lines(session, "#{window_id} #{window_name}").stream()
            .filter(line -> line.endsWith(" " + taskId))
            .map(line -> line.substring(0, line.indexOf(' ')))
            .toList();
    int killed = 0;
    for (String id : ids) {
      var kill =
          sessions
              .processes()
              .run(null, TmuxSessions.TIMEOUT, sessions.tmux("kill-window", "-t", id));
      if (kill.exitCode() == 0) {
        killed++;
        log.atInfo()
            .setMessage("task window closed")
            .addKeyValue("task", taskId)
            .addKeyValue("window", id)
            .log();
      } else {
        log.atWarn()
            .setMessage("tmux kill-window failed")
            .addKeyValue("window", id)
            .addKeyValue("task", taskId)
            .addKeyValue("cause", OneLine.clipped(kill.stderr()))
            .log();
      }
    }
    sessions.reads().changed();
    return killed;
  }

  private String newWindow(String session, String name, Path cwd, String command) {
    String ran = ExitedWindow.shellLine(command);
    String windowId =
        sessions
            .processes()
            .run(
                null,
                TmuxSessions.TIMEOUT,
                sessions.tmux(
                    "new-window",
                    "-d",
                    "-P",
                    "-F",
                    "#{window_id}",
                    "-t",
                    "=" + session + ":",
                    "-n",
                    name,
                    "-c",
                    cwd.toString(),
                    ran))
            .expectSuccess("tmux new-window " + name)
            .stdout()
            .trim();
    sessions.reads().changed();
    var rename =
        sessions
            .processes()
            .run(
                null,
                TmuxSessions.TIMEOUT,
                sessions.tmux("set-option", "-w", "-t", windowId, "automatic-rename", "off"));
    if (rename.exitCode() != 0) {
      log.atWarn()
          .setMessage("tmux window rename failed")
          .addKeyValue("window", name)
          .addKeyValue("cause", OneLine.clipped(rename.stderr()))
          .log();
    }
    return windowId;
  }

  private void ensureSession(String session) {
    var has =
        sessions
            .processes()
            .run(null, TmuxSessions.TIMEOUT, sessions.tmux("has-session", "-t", "=" + session));
    if (has.exitCode() != 0) {
      sessions
          .processes()
          .run(
              null,
              TmuxSessions.TIMEOUT,
              sessions.tmux(
                  "new-session",
                  "-d",
                  "-s",
                  session,
                  "-c",
                  sessions.environment().root().toString()))
          .expectSuccess("tmux new-session " + session);
    }
    var options =
        sessions
            .processes()
            .run(
                null,
                TmuxSessions.TIMEOUT,
                sessions.tmux(
                    "set-option",
                    "-sg",
                    "escape-time",
                    "0",
                    ";",
                    "set-option",
                    "-g",
                    "focus-events",
                    "on",
                    ";",
                    "set-option",
                    "-t",
                    session,
                    "mouse",
                    "on",
                    ";",
                    "set-option",
                    "-t",
                    session,
                    "set-titles",
                    "on",
                    ";",
                    "set-option",
                    "-t",
                    session,
                    "set-titles-string",
                    "#{?#{@jagt_alias}," + SHOWN_NAME + " (#{@jagt_alias})," + SHOWN_NAME + "}",
                    ";",
                    "set-option",
                    "-t",
                    session,
                    "status-style",
                    "bg=colour252,fg=colour235",
                    ";",
                    "set-hook",
                    "-t",
                    session,
                    "after-new-window",
                    WINDOW_OPTIONS,
                    ";",
                    "set-hook",
                    "-R",
                    "-t",
                    "=" + session + ":",
                    "after-new-window",
                    ";",
                    "bind-key",
                    "-n",
                    "S-Left",
                    "previous-window",
                    ";",
                    "bind-key",
                    "-n",
                    "S-Right",
                    "next-window"));
    if (options.exitCode() != 0) {
      log.atWarn()
          .setMessage("tmux session options failed")
          .addKeyValue("session", session)
          .addKeyValue("cause", OneLine.clipped(options.stderr()))
          .log();
    }
  }
}
