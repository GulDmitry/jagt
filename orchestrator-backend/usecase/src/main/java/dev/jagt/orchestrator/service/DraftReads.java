package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** What an agent session's input and prompt show, and whether a line typed there left it. */
@Service
@RequiredArgsConstructor
@Slf4j
public class DraftReads {

  private static final int RESUBMITS = 3;
  private static final String NUDGE = AgentWindows.NUDGE;

  private final ConfigService configService;
  private final WindowScreen windowScreen;
  private final WindowInput windowInput;
  private final AgentRoles roles;

  /** A screen that cannot be read is no screen. */
  Optional<String> shown(String session, String taskId) {
    try {
      return windowScreen.screenOf(session, taskId);
    } catch (IllegalStateException unread) {
      log.atDebug()
          .setMessage("session screen unread")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", unread.toString())
          .log();
      return Optional.empty();
    }
  }

  /**
   * A screen that cannot be read holds no draft we know of, so the nudge goes ahead as for an empty
   * prompt.
   */
  boolean composing(String session, String taskId) {
    return shown(session, taskId).filter(roles.screen()::holdsDraft).isPresent();
  }

  boolean promptOpen(String session, String taskId) {
    return shown(session, taskId).flatMap(roles.screen()::unansweredPrompt).isPresent();
  }

  boolean holdsDraft(String screen) {
    return roles.screen().holdsDraft(screen);
  }

  boolean working(String screen) {
    return roles.screen().working(screen);
  }

  boolean ownNudge(String screen) {
    return roles.screen().draft(screen).filter(DraftReads::isNudge).isPresent();
  }

  boolean nudged(String session, String taskId) {
    return windowInput.nudgeTaskWindow(session, taskId, NUDGE);
  }

  boolean submitted(String session, String taskId) {
    return windowInput.submitTaskWindow(session, taskId);
  }

  /**
   * A wrapped input shows the nudge's first row alone, which must still be most of it to be ours.
   */
  static boolean isNudge(String draft) {
    return NUDGE.startsWith(draft) && draft.length() >= NUDGE.length() / 2;
  }

  /**
   * An Enter lost to a turn ending as it landed leaves the line in the input, so it is pressed
   * again.
   */
  Optional<String> undelivered(String session, String taskId, String line) {
    Duration submitWait = configService.load().agent().submitWaitOrDefault();
    try {
      for (int pressed = 0; pressed <= RESUBMITS; pressed++) {
        Thread.sleep(submitWait);
        if (!stillTyped(session, taskId, line)) {
          return Optional.empty();
        }
        if (pressed < RESUBMITS && !windowInput.submitTaskWindow(session, taskId)) {
          return Optional.of("its window closed before the line left its input");
        }
      }
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return Optional.of("jagt stopped before the line was seen to leave the input");
    }
    String cause =
        "the line still sat unsent in the agent's input after Enter was pressed "
            + (RESUBMITS + 1)
            + " times";
    log.atWarn()
        .setMessage("nudge unsent")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", cause)
        .log();
    return Optional.of(cause);
  }

  /** A screen that cannot be read shows no line of ours, so nothing is pressed blind. */
  private boolean stillTyped(String session, String taskId, String line) {
    return shown(session, taskId)
        .flatMap(roles.screen()::draft)
        .filter(line.strip()::startsWith)
        .isPresent();
  }
}
