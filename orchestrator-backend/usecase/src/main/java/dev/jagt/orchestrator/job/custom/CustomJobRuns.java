package dev.jagt.orchestrator.job.custom;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.JobReport;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.service.assistant.Assistants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** One tick of a custom job: its prompt asked once, the summary shown or the failure booked. */
@Component
@RequiredArgsConstructor
@Slf4j
public class CustomJobRuns {

  private final Assistants assistants;
  private final JobFaults faults;
  private final NotificationSink notifications;

  void run(String id, Path promptFile, List<String> tools) {
    Answer<JobReport> answer = assistants.routing().ownJob(id, read(promptFile), tools);
    JobReport report = answer.facts().orElse(null);
    if (report == null) {
      failed(
          id,
          answer.failure().isBlank()
              ? "the call gave no answer that fits {summary, notify}"
              : answer.failure());
    } else if (report.summary().isBlank()) {
      failed(id, "the answer has no summary");
    } else {
      faults.reported(report.summary());
      if (report.notifies()) {
        notifications.send(Notification.housekeeping(Point.CUSTOM_JOB.id(), id, report.summary()));
      }
    }
  }

  private static String read(Path promptFile) {
    try {
      return Files.readString(promptFile);
    } catch (IOException unreadable) {
      throw new UncheckedIOException("the prompt file cannot be read: " + promptFile, unreadable);
    }
  }

  private void failed(String id, String cause) {
    log.atWarn()
        .setMessage("custom job failed")
        .addKeyValue("job", id)
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "no summary shown, the next tick asks again")
        .log();
    faults.faulted(cause);
  }
}
