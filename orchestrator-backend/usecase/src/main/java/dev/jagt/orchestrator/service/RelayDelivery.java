package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Gets the agent session of a task to read its context file. */
@Service
@RequiredArgsConstructor
@Slf4j
public class RelayDelivery {

  private final AgentWindows windows;
  private final SessionActivity activity;
  private final DraftReads drafts;
  private final FreshStarts freshStarts;
  private final SessionNudges nudges;

  public Reach reach(String taskId, TaskState task, FreshReason reason) {
    // A file on disk doesn't wake a running agent session — nudge it directly.
    String session = windows.session(taskId);
    Optional<FreshReason> fresh = freshReason(session, taskId, task, reason);
    if (fresh.isPresent()) {
      return relayFreshStart(taskId, task, fresh.get());
    }
    Optional<Reach> nudged = nudgedRunning(session, taskId, task);
    if (nudged.isPresent()) {
      return nudged.get();
    }
    log.atInfo()
        .setMessage("agent session re-entered")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("cause", "session was down when instructions were relayed")
        .log();
    // A re-entered session reads task_context.md again, so a relay cannot dead-end against a dead
    // agent.
    windows.revive(
        session, taskId, task.ticket().alias(), Path.of(task.placement().worktreePath()));
    return new Reach(
        "Instructions written to task_context.md; the agent session was down, so it was"
            + " re-entered to read and follow them.",
        true);
  }

  private Optional<FreshReason> freshReason(
      String session, String taskId, TaskState task, FreshReason reason) {
    if (reason.always() || activity.cold(task)) {
      return Optional.of(reason);
    }
    if (reason.freshWhenGone() && !windows.running(session, taskId)) {
      return Optional.of(reason);
    }
    return activity.contextReason(task);
  }

  private Optional<Reach> nudgedRunning(String session, String taskId, TaskState task) {
    if (!windows.running(session, taskId)) {
      return Optional.empty();
    }
    Optional<String> screen = drafts.shown(session, taskId);
    if (screen.filter(shown -> drafts.screenOf(taskId).holdsDraft(shown)).isPresent()) {
      return Optional.of(behindDraft(screen.get(), session, taskId, task));
    }
    if (!drafts.nudged(session, taskId)) {
      return Optional.empty();
    }
    return Optional.of(
        drafts
            .undelivered(session, taskId, AgentWindows.NUDGE)
            .map(cause ->
                new Reach(
                    "Instructions written to task_context.md, but the nudge failed: " + cause + ".",
                    false))
            .orElseGet(() ->
                new Reach(
                    "Instructions written to task_context.md and the agent was nudged to re-read"
                        + " them.",
                    true)));
  }

  private Reach behindDraft(String screen, String session, String taskId, TaskState task) {
    if (nudges.resubmittedOwnNudge(screen, session, taskId, task.ticket().alias())) {
      return new Reach(
          "Instructions written to task_context.md; the nudge already sat unsent in the"
              + " agent's window, so it was sent.",
          true);
    }
    nudges.nudgeOnceSent(session, taskId, task.ticket().alias());
    return new Reach(
        "Instructions written to task_context.md; the human is typing in the agent's window,"
            + " so the nudge waits until they send it.",
        false);
  }

  private Reach relayFreshStart(String taskId, TaskState task, FreshReason reason) {
    return new Reach(
        switch (freshStarts.startWhenFree(taskId, task, reason.cause())) {
          case STARTED ->
              "Instructions written to task_context.md; a fresh session was started to read them"
                  + " with task_notes.md.";
          case WAITING ->
              "Instructions written to task_context.md; the human is in the agent's window or the"
                  + " memory has no room for one more session, so the fresh session starts when"
                  + " that ends.";
          case WITHHELD ->
              "Instructions written to task_context.md; no fresh session was started: one started"
                  + " less than a minute ago, or the task reached its cap of fresh starts.";
        },
        false);
  }

  /** What the session was told; {@code told} where it was made to read what is written. */
  public record Reach(String said, boolean told) {}
}
