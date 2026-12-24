package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;

/**
 * The one line a human reads for an acceptance ending: what was checked, where, and how it ended.
 * {@code question} is blank unless the ending asks one.
 */
@Slf4j
record AcceptanceEnded(
    String task, String sha, String url, AcceptanceEnding ending, String question) {

  private static final String UNKNOWN = "unknown";

  static AcceptanceEnded of(String task, AcceptanceVerdict verdict, AcceptanceEnding ending) {
    return new AcceptanceEnded(
        task,
        verdict.sha(),
        verdict.flows().environment(),
        ending,
        ending == AcceptanceEnding.UNPROVABLE ? verdict.asked() : "");
  }

  static AcceptanceEnded of(String task, AcceptanceDecline decline, AcceptanceEnding ending) {
    boolean disputes = ending == AcceptanceEnding.DISPUTED || ending == AcceptanceEnding.ESCALATED;
    return new AcceptanceEnded(task, decline.sha(), "", ending, disputes ? decline.dispute() : "");
  }

  void log() {
    LoggingEventBuilder line =
        log.atInfo()
            .setMessage("acceptance ended")
            .addKeyValue("task", task)
            .addKeyValue("sha", sha)
            .addKeyValue("url", url.isBlank() ? UNKNOWN : url)
            .addKeyValue("verdict", ending.getLabel());
    if (!question.isBlank()) {
      line = line.addKeyValue("question", OneLine.clipped(question));
    }
    line.log();
  }
}
