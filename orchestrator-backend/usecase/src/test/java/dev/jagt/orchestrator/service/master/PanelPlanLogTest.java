package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PanelPlanLogTest {

  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final RoundQuotes quotes = mock(RoundQuotes.class);
  private final RoundFingerprints fingerprints = mock(RoundFingerprints.class);

  @Test
  void namesPlanReadAsSuchInTheLog() {
    TaskState planPending = TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build();
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("| QA | is it tested right |"));
    when(fingerprints.inputs("ABC-1", planPending)).thenReturn(Optional.of("in1"));
    when(fingerprints.planFingerprint(planPending, "in1", "")).thenReturn("fp2");
    when(quotes.plan("ABC-1", planPending)).thenReturn(Optional.empty());
    PanelPlan panel =
        new PanelPlan(
            mock(ChargedReviews.class),
            briefs,
            new RoundSources(quotes, fingerprints, new ReviewedRounds()),
            mock(MasterReview.class));
    try (FakeLogCapture log = new FakeLogCapture(PanelPlan.class)) {

      panel.plan("ABC-1", planPending, new ConfigFile.ArbiterConfig("act", null, null, null, null));

      assertThat(log.events())
          .filteredOn(event -> "master review asked".equals(event.getMessage()))
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("trigger=plan", "fingerprint=fp2");
    }
  }
}
