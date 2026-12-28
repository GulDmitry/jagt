package dev.jagt.orchestrator.job.custom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CodeHostAssistant;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.JobReport;
import dev.jagt.orchestrator.port.assistant.TrackerAssistant;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.scheduling.support.CronExpression;

class CustomJobTest {

  @TempDir private Path root;
  private final RoutingAssistant routing = mock(RoutingAssistant.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final NotificationSink notifications = mock(NotificationSink.class);
  private final CustomJobRuns runs =
      new CustomJobRuns(
          new Assistants(
              mock(CodeHostAssistant.class),
              mock(TrackerAssistant.class),
              routing,
              mock(RoundReviewer.class)),
          faults,
          notifications);
  private CustomJob job;

  @BeforeEach
  void writesThePromptFile() throws Exception {
    Path prompt = root.resolve("sweep.md");
    Files.writeString(prompt, "Sweep the tracker.");
    job =
        new CustomJob(
            new CustomJobConfig("sweep", "0 0 7 * * *", "sweep.md", List.of("mcp__acme_jira")),
            CronExpression.parse("0 0 7 * * *"),
            prompt,
            runs);
  }

  @Test
  @Tag("scenario:unattended-work/a-tick-runs-the-job")
  void asksOnceWithThePromptFileAndOnlyTheListedToolsAndShowsTheSummary() {
    when(routing.ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira")))
        .thenReturn(new Answer<>(Optional.of(new JobReport("3 stale", false)), TokenUsage.NONE));

    job.run();

    verify(routing).ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira"));
    assertThat(faults.summaries()).containsExactly("3 stale");
  }

  @Test
  @Tag("scenario:unattended-work/the-answer-says-notify")
  void tellsTheSummaryAsTheCustomJobPointWhenTheAnswerSaysNotify() {
    when(routing.ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira")))
        .thenReturn(new Answer<>(Optional.of(new JobReport("3 stale", true)), TokenUsage.NONE));

    job.run();

    verify(notifications).send(Notification.housekeeping("custom-job", "sweep", "3 stale"));
  }

  @Test
  @Tag("scenario:unattended-work/the-answer-says-notify")
  void tellsNobodyWhenTheAnswerSaysNoNotify() {
    when(routing.ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira")))
        .thenReturn(new Answer<>(Optional.of(new JobReport("3 stale", false)), TokenUsage.NONE));

    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  @Tag("scenario:unattended-work/the-answer-does-not-fit")
  void returnsTheFailureTheAnswerNamedAndShowsNoSummary() {
    when(routing.ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira")))
        .thenReturn(Answer.failed(TokenUsage.NONE, "acme-jira tool denied"));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("acme-jira tool denied"));
    assertThat(faults.summaries()).isEmpty();
  }

  @Test
  @Tag("scenario:unattended-work/the-answer-does-not-fit")
  void returnsTheMissingFitWhenTheCallGaveNoAnswerAndNamedNothing() {
    when(routing.ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira")))
        .thenReturn(Answer.unavailable());

    JobOutcome outcome = job.run();

    assertThat(outcome)
        .isEqualTo(JobOutcome.faulted("the call gave no answer that fits {summary, notify}"));
  }

  @Test
  @Tag("scenario:unattended-work/the-answer-does-not-fit")
  void returnsTheFailureWhenTheAnswerHoldsNoSummary() {
    when(routing.ownJob("sweep", "Sweep the tracker.", List.of("mcp__acme_jira")))
        .thenReturn(new Answer<>(Optional.of(new JobReport("  ", true)), TokenUsage.NONE));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("the answer has no summary"));
    assertThat(faults.summaries()).isEmpty();
  }

  @Test
  void failsTheRunWithoutAskingModelWhenPromptFileCannotBeRead() throws Exception {
    Files.delete(root.resolve("sweep.md"));

    assertThatThrownBy(job::run).isInstanceOf(UncheckedIOException.class);
    verify(routing, org.mockito.Mockito.never())
        .ownJob(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void schedulesByItsCronAndNotByAnInterval() {
    assertThat(job.cron()).isPresent();
    assertThat(job.every()).isNull();
  }
}
