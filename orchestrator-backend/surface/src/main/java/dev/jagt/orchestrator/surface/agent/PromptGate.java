package dev.jagt.orchestrator.surface.agent;

import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.FreshReason;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A prompt typed into a session whose cache has expired or whose context is large is the same
 * instruction as one jagt relays, so it goes to a fresh session. The human's message is never lost:
 * it is blocked only after it is on disk and the fresh window is launched, and any failure lets it
 * through.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PromptGate {

  private static final String SLASH_COMMAND = "/";
  private static final String PASTED_IMAGE = "[Image #";

  private final SessionRelay sessions;
  private final AgentWords words;
  private final SessionActivity activity;

  private static boolean notRelayable(String prompt) {
    return prompt.isBlank() || prompt.startsWith(SLASH_COMMAND) || prompt.contains(PASTED_IMAGE);
  }

  public String answer(
      String taskId, @Nullable TaskState task, String prompt, Optional<Path> promptingLog) {
    if (task == null || notRelayable(prompt)) {
      return "";
    }
    Optional<FreshReason> fresh = activity.freshReason(task, promptingLog);
    if (fresh.isEmpty()) {
      return "";
    }
    try {
      if (!sessions.relayUnderCold(taskId, prompt, fresh.get())) {
        return notRelayed(taskId, "the agent's window holds an unanswered question");
      }
    } catch (IllegalStateException e) {
      log.atWarn()
          .setMessage("cold prompt not relayed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", OneLine.clipped(e.toString()))
          .log();
      return "";
    }
    log.atInfo()
        .setMessage("cold prompt sent to a fresh session")
        .addKeyValue("task", taskId)
        .log();
    return words.blockedPrompt(
        "Your message moved to a fresh session of this task, which is working on it now: %s."
            .formatted(activity.handOverClause(fresh.get())));
  }

  private String notRelayed(String taskId, String cause) {
    log.atWarn()
        .setMessage("cold prompt not relayed")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", cause)
        .log();
    return "";
  }
}
