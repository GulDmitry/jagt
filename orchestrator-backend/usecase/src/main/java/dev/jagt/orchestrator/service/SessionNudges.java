package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.FileStamps;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

/** The nudge that points a session at its context file, and the human's draft it waits behind. */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionNudges {

  private final StateService stateService;
  private final WindowScreen windowScreen;
  private final WindowInput windowInput;
  private final AgentRoles roles;
  private final AgentWindows windows;
  private final DraftReads drafts;
  private final FreshStarts freshStarts;

  private final Set<String> draftWaits = ConcurrentHashMap.newKeySet();

  /** Whether the human has an unsent draft in the task's window. */
  public boolean composing(String taskId) {
    return drafts.composing(windows.session(taskId), taskId);
  }

  /** Our own nudge left unsent is no human's draft: Enter is pressed on it, never waited for. */
  boolean resubmittedOwnNudge(
      String screen, String session, String taskId, @Nullable String alias) {
    boolean own = roles.screen().draft(screen).filter(DraftReads::isNudge).isPresent();
    if (!own || !windowInput.submitTaskWindow(session, taskId)) {
      return false;
    }
    log.atInfo()
        .setMessage("nudge resubmitted")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", alias)
        .addKeyValue("cause", "its own nudge sat unsent in the agent's input")
        .log();
    return true;
  }

  public boolean cold(String taskId) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .filter(windows::cold)
        .isPresent();
  }

  /**
   * Whether the session's log was written after {@code millis}; false where it keeps none jagt can
   * find.
   */
  public boolean loggedSince(String taskId, long millis) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .map(taskState -> taskState.placement().worktreePath())
        .flatMap(worktree -> roles.transcript().sessionLogOf(Path.of(worktree)))
        .filter(log -> FileStamps.modified(log) > millis)
        .isPresent();
  }

  /**
   * A line typed over a draft is glued to it and sent as the human's, so the nudge waits for an
   * empty prompt.
   */
  void nudgeOnceSent(String session, String taskId, @Nullable String alias) {
    if (!draftWaits.add(taskId)) {
      return;
    }
    log.atInfo()
        .setMessage("nudge waits")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", alias)
        .addKeyValue("cause", "the human is typing in the agent's window")
        .log();
    Duration draftPoll = windows.draftPoll();
    Thread.startVirtualThread(() -> nudgeWhenSent(session, taskId, draftPoll));
  }

  private void nudgeWhenSent(String session, String taskId, Duration draftPoll) {
    try {
      while (windows.running(session, taskId) && drafts.composing(session, taskId)) {
        Thread.sleep(draftPoll);
      }
      stateService
          .task(taskId)
          .ifPresent(task -> {
            if (windows.cold(task)) {
              freshStarts.startWhenFree(taskId, task, FreshReason.IDLE_PAST_CACHE.cause());
            } else if (windows.running(session, taskId)
                && windowInput.nudgeTaskWindow(session, taskId, AgentWindows.NUDGE)) {
              drafts.undelivered(session, taskId, AgentWindows.NUDGE);
            }
          });
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
    } finally {
      draftWaits.remove(taskId);
    }
  }

  /**
   * Enter pressed on jagt's own nudge left in the input of an idle session; never on any other
   * text.
   */
  public boolean resubmitUnsentNudge(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    String session = windows.session(id);
    try {
      boolean unsent =
          windowScreen
              .screenOf(session, id)
              .filter(shown -> !roles.screen().working(shown))
              .flatMap(roles.screen()::draft)
              .filter(DraftReads::isNudge)
              .isPresent();
      if (unsent && cold(id)) {
        stateService
            .task(id)
            .ifPresent(
                task -> freshStarts.startWhenFree(id, task, FreshReason.IDLE_PAST_CACHE.cause()));
        return false;
      }
      return unsent && windowInput.submitTaskWindow(session, id);
    } catch (IllegalStateException
        | IllegalArgumentException
        | UncheckedIOException
        | JacksonException unread) {
      log.atDebug()
          .setMessage("session screen unread")
          .addKeyValue("task", id)
          .addKeyValue("cause", unread.toString())
          .log();
      return false;
    }
  }
}
