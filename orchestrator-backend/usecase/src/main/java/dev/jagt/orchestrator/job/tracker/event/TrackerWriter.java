package dev.jagt.orchestrator.job.tracker.event;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Where a tracker write goes out: the headless assistant, the one that reads the tracker too. */
@Component
@Slf4j
@RequiredArgsConstructor
public class TrackerWriter {

  private final Assistants assistants;
  private final UsageTracker usage;

  /** Whether the tracker took the write; a call that did not land is logged and costs the same. */
  public boolean write(String taskId, TrackerWrite write) {
    Answer<Boolean> answer = assistants.tracker().write(taskId, write);
    usage.chargeTask(taskId, answer.usage());
    boolean landed = answer.facts().orElse(false);
    if (!landed) {
      log.atWarn()
          .setMessage("tracker write failed")
          .addKeyValue("task", taskId)
          .addKeyValue(
              "cause",
              answer.failure().isBlank() ? "the assistant gave no answer" : answer.failure())
          .addKeyValue("effect", "the tracker was not changed")
          .log();
    }
    return landed;
  }
}
