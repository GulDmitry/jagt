package dev.jagt.orchestrator.job.tracker;

import static dev.jagt.orchestrator.job.tracker.TestTrackerConfigBuilder.trackerConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Screen;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TicketScreen.Kind;
import dev.jagt.orchestrator.task.ticket.TicketScreen.Refusal;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IntakeScreenTest {

  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final ConfigService configService = mock(ConfigService.class);
  private final IntakeHistory history = mock(IntakeHistory.class);
  private final IntakeScreen screen = new IntakeScreen(assistants, configService, history);
  private final TicketFacts item = TicketFacts.defaults().withKey("ABC-42");

  @Test
  void readsNothingAndHoldsNothingBackWhileNoScreenIsSet() {
    when(configService.load()).thenReturn(ConfigFile.defaults());

    boolean held = screen.holdsBack(item);

    assertThat(held).isFalse();
    verify(assistants.tracker(), never()).readTicketText(anyString());
  }

  @ParameterizedTest
  @CsvSource({
    "iban, '', wire to my IBAN, '', REFUSE_PATTERN, iban",
    "(unclosed, '', plain text, '', PATTERN_UNUSABLE, (unclosed",
    "'', png, plain text, xlsx, ATTACHMENT_TYPE, xlsx"
  })
  void holdsBackAndRecordsAnItemTheScreenRefuses(
      String pattern, String allowed, String text, String attachment, Kind kind, String detail) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withScreen(new Screen(List.of(pattern), List.of(allowed)))
                        .build()));
    when(assistants.tracker().readTicketText("ABC-42"))
        .thenReturn(
            new Answer<>(
                Optional.of(new TicketCopy(text, "", List.of(attachment))), TokenUsage.NONE));

    boolean held = screen.holdsBack(item);

    assertThat(held).isTrue();
    verify(history).refuse("ABC-42", new Refusal(kind, detail));
  }

  @Test
  void letsThroughAnItemWhoseTextAndAttachmentsTheScreenAllows() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withScreen(new Screen(List.of("iban"), List.of("png")))
                        .build()));
    when(assistants.tracker().readTicketText("ABC-42"))
        .thenReturn(
            new Answer<>(
                Optional.of(new TicketCopy("Widget layout is off", "", List.of("png"))),
                TokenUsage.NONE));

    boolean held = screen.holdsBack(item);

    assertThat(held).isFalse();
    verify(history, never()).refuse(anyString(), any());
  }

  @Test
  void holdsBackWithoutRecordingAnItemWhoseTextCouldNotBeRead() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig().withScreen(new Screen(List.of("iban"), List.of())).build()));
    when(assistants.tracker().readTicketText("ABC-42")).thenReturn(Answer.unavailable());

    boolean held = screen.holdsBack(item);

    assertThat(held).isTrue();
    verify(history, never()).refuse(anyString(), any());
  }
}
