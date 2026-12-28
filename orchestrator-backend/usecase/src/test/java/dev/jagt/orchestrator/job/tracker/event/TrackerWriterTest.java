package dev.jagt.orchestrator.job.tracker.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TrackerWriterTest {

  private static final TrackerWrite WRITE = new TrackerWrite("In Progress", "taken ABC-42");

  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final UsageTracker usage = mock(UsageTracker.class);
  private final TrackerWriter writer = new TrackerWriter(assistants, usage);

  @Test
  void aWriteTheTrackerTookLandsAndItsCallIsCharged() {
    when(assistants.tracker().write("ABC-42", WRITE))
        .thenReturn(new Answer<>(Optional.of(true), TokenUsage.NONE));

    boolean landed = writer.write("ABC-42", WRITE);

    assertThat(landed).isTrue();
    verify(usage).chargeTask("ABC-42", TokenUsage.NONE);
  }

  @Test
  void aWriteTheTrackerRefusedDoesNotLandButItsCallIsCharged() {
    when(assistants.tracker().write("ABC-42", WRITE))
        .thenReturn(new Answer<>(Optional.of(false), TokenUsage.NONE));

    boolean landed = writer.write("ABC-42", WRITE);

    assertThat(landed).isFalse();
    verify(usage).chargeTask("ABC-42", TokenUsage.NONE);
  }

  @Test
  void aCallThatGaveNoAnswerDoesNotLand() {
    when(assistants.tracker().write("ABC-42", WRITE))
        .thenReturn(Answer.failed(TokenUsage.NONE, "model unreachable"));

    assertThat(writer.write("ABC-42", WRITE)).isFalse();
  }
}
