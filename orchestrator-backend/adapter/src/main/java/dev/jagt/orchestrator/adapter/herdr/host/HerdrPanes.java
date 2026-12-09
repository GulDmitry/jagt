package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.ExitedWindow;
import dev.jagt.orchestrator.adapter.terminal.ShellWords;
import dev.jagt.orchestrator.port.terminal.SessionHost;
import dev.jagt.orchestrator.port.terminal.SessionHost.WindowsUnreadable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** What is typed into, read from and sent to a window's first pane. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrPanes {

  private static final String DIGIT_PREFIX = "DIGIT_";

  private static final Map<SessionHost.Key, String> KEY_NAMES =
      Map.of(
          SessionHost.Key.ESCAPE, "esc",
          SessionHost.Key.UP, "up",
          SessionHost.Key.DOWN, "down",
          SessionHost.Key.LEFT, "left",
          SessionHost.Key.RIGHT, "right",
          SessionHost.Key.TAB, "tab",
          SessionHost.Key.SPACE, "space",
          SessionHost.Key.ENTER, "enter",
          SessionHost.Key.CTRL_C, "ctrl+c",
          SessionHost.Key.CTRL_U, "ctrl+u");

  private static final String TYPED_LINE = "exec sh -c ";

  private final HerdrApi api;
  private final HerdrReads reads;

  /** A tab has no command of its own, so the line is typed into its shell, which it replaces. */
  void type(String session, HerdrReads.Window window, String command) {
    api.call(
        session,
        "pane.send_text",
        Map.of(
            "pane_id",
            window.paneId(),
            "text",
            TYPED_LINE + ShellWords.quoted(ExitedWindow.shellLine(command)) + "\n"));
  }

  Optional<Boolean> running(String session, HerdrReads.Window window) {
    return api.ifPaneThere(() -> agentRunning(session, window));
  }

  Optional<String> exitTail(String session, HerdrReads.Window window) {
    return api.ifPaneThere(() ->
            agentRunning(session, window)
                ? Optional.<String>empty()
                : ExitedWindow.printedBeforeExit(read(session, window, false)))
        .flatMap(tail -> tail);
  }

  Optional<String> screen(String session, HerdrReads.Window window) {
    return api.ifPaneThere(() -> read(session, window, true));
  }

  boolean deliver(HerdrReads.Window window, Consumer<HerdrReads.Window> send) {
    boolean sent =
        api.ifPaneThere(
                () -> {
                  send.accept(window);
                  return true;
                })
            .isPresent();
    if (sent) {
      reads.changed();
    }
    return sent;
  }

  void nudge(String session, HerdrReads.Window window, String message) {
    api.call(
        session,
        "pane.send_input",
        Map.of("pane_id", window.paneId(), "text", message, "keys", List.of("enter")));
  }

  void press(String session, HerdrReads.Window window, SessionHost.Key key) {
    api.call(
        session,
        "pane.send_keys",
        Map.of("pane_id", window.paneId(), "keys", List.of(keyName(key))));
  }

  static String keyName(SessionHost.Key key) {
    String name = key.name();
    if (name.startsWith(DIGIT_PREFIX)) {
      return name.substring(DIGIT_PREFIX.length());
    }
    return Objects.requireNonNull(KEY_NAMES.get(key));
  }

  private String read(String session, HerdrReads.Window window, boolean styled) {
    return api.call(
            session,
            "pane.read",
            Map.of(
                "pane_id",
                window.paneId(),
                "source",
                "visible",
                "format",
                styled ? "ansi" : "text",
                "strip_ansi",
                !styled))
        .path("read")
        .path("text")
        .asString("");
  }

  /**
   * Anything in the foreground but the pane's own process is the agent; a line typed and not yet
   * exited, or not yet echoed within the start window, is the agent about to be.
   */
  private boolean agentRunning(String session, HerdrReads.Window window) {
    JsonNode info =
        api.call(session, "pane.process_info", Map.of("pane_id", window.paneId()))
            .path("process_info");
    JsonNode shell = info.path("shell_pid");
    if (!shell.isNumber()) {
      throw new WindowsUnreadable("herdr pane " + window.paneId() + " reports no shell process");
    }
    boolean foreign =
        info.path("foreground_processes")
            .valueStream()
            .anyMatch(process -> process.path("pid").asLong() != shell.asLong());
    if (foreign) {
      return true;
    }
    String screen = read(session, window, false);
    if (screen.contains(TYPED_LINE)) {
      return !ExitedWindow.hasExited(screen);
    }
    return reads.starting(window);
  }
}
