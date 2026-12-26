package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.observe.Reading;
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
  private final StateService stateService;
  private final SessionRoles roles;

  /**
   * The screen, where it holds a draft. A screen that cannot be read holds no draft we know of, so
   * the nudge goes ahead as for an empty prompt.
   */
  Optional<String> draftScreen(String session, String taskId) {
    if (windowScreen.screenOf(session, taskId) instanceof Reading.Read<String>(String screen)
        && screenOf(taskId).holdsDraft(screen)) {
      return Optional.of(screen);
    }
    return Optional.empty();
  }

  /** A screen that cannot be read shows no prompt we know of. */
  boolean promptOpen(String session, String taskId) {
    return windowScreen.screenOf(session, taskId) instanceof Reading.Read<String>(String screen)
        && screenOf(taskId).unansweredPrompt(screen).isPresent();
  }

  /** A screen that cannot be read shows no work, so no key is pressed blind. */
  boolean working(String session, String taskId) {
    return windowScreen.screenOf(session, taskId) instanceof Reading.Read<String>(String screen)
        && screenOf(taskId).working(screen);
  }

  /** A screen that cannot be read shows no nudge of ours, so nothing is pressed blind. */
  boolean unsentNudge(String session, String taskId) {
    return windowScreen.screenOf(session, taskId) instanceof Reading.Read<String>(String screen)
        && !screenOf(taskId).working(screen)
        && ownNudge(taskId, screen);
  }

  /**
   * A wrapped input shows the nudge's first row alone, which must still be most of it to be ours.
   */
  boolean ownNudge(String taskId, String screen) {
    return screenOf(taskId)
        .draft(screen)
        .filter(draft -> NUDGE.startsWith(draft) && draft.length() >= NUDGE.length() / 2)
        .isPresent();
  }

  /** The screen reader of the CLI the task's session runs in. */
  AgentScreen screenOf(String taskId) {
    return stateService
        .task(taskId)
        .map(task -> roles.of(task).screen())
        .orElseGet(() -> roles.running().screen());
  }

  boolean nudged(String session, String taskId) {
    return windowInput.nudgeTaskWindow(session, taskId, NUDGE);
  }

  boolean submitted(String session, String taskId) {
    return windowInput.submitTaskWindow(session, taskId);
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
    return windowScreen.screenOf(session, taskId) instanceof Reading.Read<String>(String screen)
        && screenOf(taskId).draft(screen).filter(line.strip()::startsWith).isPresent();
  }
}
