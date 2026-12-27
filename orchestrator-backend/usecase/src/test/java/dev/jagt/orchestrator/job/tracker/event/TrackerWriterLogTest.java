package dev.jagt.orchestrator.job.tracker.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TrackerWriterLogTest {

  private static final TrackerWrite WRITE = new TrackerWrite("In Progress", "taken ABC-42");

  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final TrackerWriter writer = new TrackerWriter(assistants, mock(UsageTracker.class));

  @Test
  void aRefusedWriteIsWarnedWithTheAssistantGivingNoAnswer() {
    when(assistants.tracker().write("ABC-42", WRITE))
        .thenReturn(new Answer<>(Optional.of(false), TokenUsage.NONE));

    try (FakeLogCapture log = new FakeLogCapture(TrackerWriter.class)) {
      writer.write("ABC-42", WRITE);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("WARN");
            assertThat(event.getFormattedMessage()).isEqualTo("tracker write failed");
            assertThat(event.getKeyValuePairs().toString())
                .contains("the assistant gave no answer", "ABC-42");
          });
    }
  }

  @Test
  void aFailedCallIsWarnedWithItsOwnFailureAsTheCause() {
    when(assistants.tracker().write("ABC-42", WRITE))
        .thenReturn(Answer.failed(TokenUsage.NONE, "model unreachable"));

    try (FakeLogCapture log = new FakeLogCapture(TrackerWriter.class)) {
      writer.write("ABC-42", WRITE);

      assertThat(log.events())
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .asString()
          .contains("model unreachable")
          .doesNotContain("the assistant gave no answer");
    }
  }

  @Test
  void aLandedWriteLogsNothing() {
    when(assistants.tracker().write("ABC-42", WRITE))
        .thenReturn(new Answer<>(Optional.of(true), TokenUsage.NONE));

    try (FakeLogCapture log = new FakeLogCapture(TrackerWriter.class)) {
      writer.write("ABC-42", WRITE);

      assertThat(log.events()).isEmpty();
    }
  }
}
