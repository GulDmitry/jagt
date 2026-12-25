package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Writes the context file of a task and gets the agent session to read it. */
@Service
@RequiredArgsConstructor
@Slf4j
public class RelayDelivery {

  private final AgentWindows windows;
  private final SessionActivity activity;
  private final DraftReads drafts;
  private final FreshStarts freshStarts;
  private final SessionNudges nudges;

  String relay(String taskId, TaskState task, String instructions, FreshReason reason) {
    write(taskId, task, instructions);
    return reach(taskId, task, reason);
  }

  String reach(String taskId, TaskState task, FreshReason reason) {
    // A file on disk doesn't wake a running agent session — nudge it directly.
    String session = windows.session(taskId);
    Optional<FreshReason> fresh = freshReason(session, taskId, task, reason);
    if (fresh.isPresent()) {
      return relayFreshStart(taskId, task, fresh.get());
    }
    Optional<String> nudged = nudgedRunning(session, taskId, task);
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
    return "Instructions written to task_context.md; the agent session was down, so it was"
        + " re-entered to read and follow them.";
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

  private Optional<String> nudgedRunning(String session, String taskId, TaskState task) {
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
                "Instructions written to task_context.md, but the nudge failed: " + cause + ".")
            .orElse(
                "Instructions written to task_context.md and the agent was nudged to re-read"
                    + " them."));
  }

  private String behindDraft(String screen, String session, String taskId, TaskState task) {
    if (nudges.resubmittedOwnNudge(screen, session, taskId, task.ticket().alias())) {
      return "Instructions written to task_context.md; the nudge already sat unsent in the"
          + " agent's window, so it was sent.";
    }
    nudges.nudgeOnceSent(session, taskId, task.ticket().alias());
    return "Instructions written to task_context.md; the human is typing in the agent's window,"
        + " so the nudge waits until they send it.";
  }

  void write(String taskId, TaskState task, String given) {
    String instructions = UntakenRound.in(task, given);
    Path contextFile =
        Path.of(task.placement().worktreePath()).resolve(Artifact.CONTEXT.fileName());
    // One relay at a time per task: interleaving two writes to one file loses an instruction.
    synchronized (windows.contextLock(taskId)) {
      FileIo.write(contextFile, instructions);
    }
    // The opening line only: a brief runs to hundreds of lines.
    log.atInfo()
        .setMessage("instructions relayed")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("chars", instructions.length())
        .addKeyValue("said", OneLine.clipped(instructions.lines().findFirst().orElse("(empty)")))
        .log();
  }

  private String relayFreshStart(String taskId, TaskState task, FreshReason reason) {
    return switch (freshStarts.startWhenFree(taskId, task, reason.cause())) {
      case STARTED ->
          "Instructions written to task_context.md; a fresh session was started to read them with"
              + " task_notes.md.";
      case WAITING ->
          "Instructions written to task_context.md; the human is in the agent's window or the"
              + " memory has no room for one more session, so the fresh session starts when"
              + " that ends.";
      case WITHHELD ->
          "Instructions written to task_context.md; no fresh session was started: one started"
              + " less than a minute ago, or the task reached its cap of fresh starts.";
    };
  }
}
