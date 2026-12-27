package dev.jagt.orchestrator.command.builtin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.delivery.SendProbe;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class NotifyCommandTest {

  private final SendProbe probe = mock(SendProbe.class);
  private final NotifyCommand command = new NotifyCommand(probe);

  @Test
  @Tag("scenario:notification-routing/a-test-to-a-marked-channel")
  void saysTheChannelDeliveredTheTestMessage() {
    when(probe.send("chat")).thenReturn(new Delivery.Delivered());

    assertThat(command.run(" chat ")).isEqualTo("chat delivered the test message");
  }

  @Test
  @Tag("scenario:notification-routing/a-test-fails")
  void showsTheReasonOfFailedTest() {
    when(probe.send("chat")).thenReturn(new Delivery.Failed(false, "signed out"));

    assertThat(command.run("chat")).isEqualTo("chat did not deliver the test message: signed out");
  }

  @Test
  @Tag("scenario:notification-routing/a-test-fails")
  void showsTheReasonOfSkippedTest() {
    when(probe.send("chat")).thenReturn(new Delivery.Skipped("already posted"));

    assertThat(command.run("chat")).isEqualTo("chat skipped the test message: already posted");
  }

  @Test
  void asksForChannelWhenNoneIsNamed() {
    when(probe.channelNames()).thenReturn(List.of("chat", "desk"));

    assertThatThrownBy(() -> command.run(""))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("[chat, desk]");
  }

  @Test
  void isNeverPressedByTheMaster() {
    assertThat(command.whyNotTheArbiter()).isPresent();
  }

  @Test
  void isListedOnlyWhereChannelExists() {
    when(probe.channelNames()).thenReturn(List.of());

    assertThat(command.available()).isFalse();
  }

  @Test
  void isTypedAsNotify() {
    assertThat(command.id()).isEqualTo("notify");
  }

  @Test
  void isTypedWithTheChannelToTest() {
    assertThat(command.usage()).containsExactly("notify <channel>");
  }

  @Test
  void tellsInTheCommandListWhatItSends() {
    assertThat(command.hint()).isEqualTo("send one test message to a notification channel");
  }

  @Test
  void sortsAfterTheVerbsUsedMore() {
    assertThat(command.rank()).isEqualTo(188);
  }

  @Test
  void isListedWhereChannelExists() {
    when(probe.channelNames()).thenReturn(List.of("chat"));

    assertThat(command.available()).isTrue();
  }
}
