package dev.jagt.orchestrator.surface.agent;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A prompt typed into a session whose cache has expired is the same instruction as one jagt relays,
 * so it goes to a fresh session. The human's message is never lost: it is blocked only after it is
 * on disk and the fresh window is launched, and any failure lets it through.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PromptGate {

  private static final String SLASH_COMMAND = "/";
  private static final String PASTED_IMAGE = "[Image #";

  private final SessionRelay sessions;
  private final AgentWords words;
  private final AgentTranscript transcript;
  private final ConfigService configService;

  private static boolean notRelayable(String prompt) {
    return prompt.isBlank() || prompt.startsWith(SLASH_COMMAND) || prompt.contains(PASTED_IMAGE);
  }

  public String answer(String taskId, @Nullable TaskState task, String prompt) {
    if (task == null || notRelayable(prompt) || !cold(task)) {
      return "";
    }
    try {
      if (!sessions.relayUnderCold(taskId, prompt)) {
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
        ("Your message moved to a fresh session of this task, which is working on it now: this one"
                + " stood idle for over %s, so its cache had expired.")
            .formatted(threshold()));
  }

  private String notRelayed(String taskId, String cause) {
    log.atWarn()
        .setMessage("cold prompt not relayed")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", cause)
        .log();
    return "";
  }

  private String threshold() {
    Duration lifetime = configService.load().agent().cacheLifetimeOrDefault();
    return lifetime.toMinutes() % 60 == 0
        ? lifetime.toHours() + "h"
        : lifetime.toMinutes() + " min";
  }

  private boolean cold(TaskState task) {
    return SessionPhase.cold(
        task.work().session(), transcript, configService.load().agent().cacheLifetimeOrDefault());
  }
}
