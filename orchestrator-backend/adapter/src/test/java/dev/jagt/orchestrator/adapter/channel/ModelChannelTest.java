package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.channel.ModelChannels;
import dev.jagt.orchestrator.notify.channel.ModelChannels.Resolved;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChannelReport;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChannelReport.Outcome;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelChannelTest {

  private static final ChannelAddress CHAT = new ChannelAddress("chat", "model", "", List.of());
  private static final ChannelMessage BARE =
      new ChannelMessage(
          "acceptance-passed",
          "ABC-42",
          null,
          "",
          "",
          new Attempt("ABC-42/acceptance-passed/k1/chat", 1, false, Map.of()));

  @TempDir private Path root;
  private final ModelChannels channels = mock(ModelChannels.class);
  private final Assistants assistants = mock(Assistants.class);
  private final RoutingAssistant routing = mock(RoutingAssistant.class);
  private ModelChannel channel;

  @BeforeEach
  void channelWithReadablePrompt() throws IOException {
    Path prompt = root.resolve("chat.md");
    Files.writeString(prompt, "Post it.");
    ModelSettings settings =
        new ModelSettings(prompt, List.of("browser"), Duration.ofMinutes(5), null, null);
    when(channels.of("chat")).thenReturn(new Resolved(settings, List.of()));
    when(assistants.routing()).thenReturn(routing);
    channel = new ModelChannel(channels, assistants);
  }

  @Test
  void isTheDriverOfKindModel() {
    assertThat(channel.kind()).isEqualTo("model");
  }

  @Test
  @Tag("scenario:notification-routing/a-point-is-delivered")
  void settlesWhenTheAnswerIsDeliveredWithEvidence() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChannelReport(Outcome.DELIVERED, false, "", "message 17")),
                TokenUsage.NONE));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isInstanceOf(Delivery.Delivered.class);
  }

  @Test
  @Tag("scenario:notification-routing/the-answer-cannot-be-trusted")
  void failsWithoutRetryWhenDeliveredCarriesNoEvidence() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChannelReport(Outcome.DELIVERED, false, "", " ")),
                TokenUsage.NONE));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery)
        .isEqualTo(new Delivery.Failed(false, "answer invalid: delivered with no evidence"));
  }

  @Test
  @Tag("scenario:notification-routing/a-point-is-skipped")
  void settlesWhenTheAnswerIsSkipped() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChannelReport(Outcome.SKIPPED, false, "already posted", "")),
                TokenUsage.NONE));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isEqualTo(new Delivery.Skipped("already posted"));
  }

  @Test
  @Tag("scenario:notification-routing/a-point-is-skipped")
  void saysNoReasonGivenWhenTheSkippedAnswerHoldsNone() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChannelReport(Outcome.SKIPPED, false, " ", "")), TokenUsage.NONE));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isEqualTo(new Delivery.Skipped("no reason given"));
  }

  @Test
  @Tag("scenario:notification-routing/a-retry-is-asked-for")
  void retriesWhenTheModelSaysFailedWithRetry() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChannelReport(Outcome.FAILED, true, "chat not loaded", "")),
                TokenUsage.NONE));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isEqualTo(new Delivery.Failed(true, "chat not loaded"));
  }

  @Test
  @Tag("scenario:notification-routing/a-retry-is-not-asked-for")
  void doesNotRetryWhenTheModelSaysFailedWithoutRetry() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChannelReport(Outcome.FAILED, false, "signed out", "")),
                TokenUsage.NONE));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isEqualTo(new Delivery.Failed(false, "signed out"));
  }

  @Test
  @Tag("scenario:notification-routing/the-answer-cannot-be-trusted")
  void failsWithoutRetryAndNamesTheCauseWhenNoAnswerCame() {
    when(routing.deliver(any(), any(), any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "run timed out"));

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isEqualTo(new Delivery.Failed(false, "answer invalid: run timed out"));
  }

  @Test
  @Tag("scenario:notification-routing/the-answer-cannot-be-trusted")
  void failsWithoutRetryWhenTheAnswerBreaksTheSchema() {
    when(routing.deliver(any(), any(), any(), any())).thenReturn(Answer.unavailable());

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery)
        .isEqualTo(new Delivery.Failed(false, "answer invalid: no answer fits the schema"));
  }
}
