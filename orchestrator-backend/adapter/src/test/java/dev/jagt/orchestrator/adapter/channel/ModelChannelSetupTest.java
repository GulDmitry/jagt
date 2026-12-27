package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.channel.ModelChannels;
import dev.jagt.orchestrator.notify.channel.ModelChannels.Resolved;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Fault;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelChannelSetupTest {

  private static final ChannelAddress CHAT = new ChannelAddress("chat", "model", "", List.of());
  private static final ChannelMessage BARE =
      new ChannelMessage(
          "acceptance-passed", "ABC-42", null, "", "", new Attempt("k1", 1, false, Map.of()));

  @TempDir private Path root;
  private final ModelChannels channels = mock(ModelChannels.class);
  private final Assistants assistants = mock(Assistants.class);
  private final RoutingAssistant routing = mock(RoutingAssistant.class);

  @Test
  void failsWithoutRetryWhenThePromptFileCannotBeRead() throws IOException {
    Path prompt = root.resolve("gone.md");
    ModelSettings settings =
        new ModelSettings(prompt, List.of("browser"), Duration.ofMinutes(5), null, null);
    when(channels.of("chat")).thenReturn(new Resolved(settings, List.of()));
    ModelChannel channel = new ModelChannel(channels, assistants);

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isEqualTo(new Delivery.Failed(false, "prompt file cannot be read"));
  }

  @Test
  void failsWithoutRetryAndNeverAsksTheModelWhenTheSettingsAreWrong() throws IOException {
    Files.writeString(root.resolve("chat.md"), "Post it.");
    when(channels.of("chat"))
        .thenReturn(new Resolved(null, List.of(new Fault("prompt", "is missing"))));
    when(assistants.routing()).thenReturn(routing);
    ModelChannel channel = new ModelChannel(channels, assistants);

    Delivery delivery = channel.deliver(CHAT, BARE);

    assertThat(delivery).isInstanceOf(Delivery.Failed.class);
    verify(routing, never()).deliver(any(), any(), any(), any());
  }

  @Test
  void answersTheFaultsOfItsSettings() {
    when(channels.faults("chat")).thenReturn(List.of(new Fault("tools", "names [ghost]")));
    ModelChannel channel = new ModelChannel(channels, assistants);

    assertThat(channel.faults(CHAT)).extracting(Fault::setting).containsExactly("tools");
  }
}
