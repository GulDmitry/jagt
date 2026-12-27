package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.channel.ModelChannels;
import dev.jagt.orchestrator.notify.channel.ModelChannels.Resolved;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ModelChannelInputTest {

  private static final ChannelAddress CHAT = new ChannelAddress("chat", "model", "", List.of());
  private static final Attempt FIRST =
      new Attempt("ABC-42/acceptance-passed/k1/chat", 1, false, Map.of("request", "http://r/42"));

  @TempDir private Path root;
  private final ModelChannels channels = mock(ModelChannels.class);
  private final Assistants assistants = mock(Assistants.class);
  private final RoutingAssistant routing = mock(RoutingAssistant.class);
  private ModelSettings settings;
  private ModelChannel channel;

  @BeforeEach
  void channelWhoseModelDelivers() throws IOException {
    Path prompt = root.resolve("chat.md");
    Files.writeString(prompt, "Post it.");
    settings = new ModelSettings(prompt, List.of("browser"), Duration.ofMinutes(5), null, null);
    when(channels.of("chat")).thenReturn(new Resolved(settings, List.of()));
    when(assistants.routing()).thenReturn(routing);
    when(routing.deliver(any(), any(), any(), any())).thenReturn(Answer.unavailable());
    channel = new ModelChannel(channels, assistants);
  }

  @Test
  @Tag("scenario:notification-routing/a-point-is-sent")
  void givesThePromptOneJsonObjectOfTheKeyTheAttemptAndEveryPlaceholder() {
    channel.deliver(CHAT, new ChannelMessage("acceptance-passed", "ABC-42", null, "", "", FIRST));

    ArgumentCaptor<String> input = ArgumentCaptor.forClass(String.class);
    verify(routing).deliver(eq("chat"), eq("Post it."), input.capture(), eq(settings));
    JsonNode sent = new JsonMapper().readTree(input.getValue());
    assertThat(sent.path("point").asString()).isEqualTo("acceptance-passed");
    assertThat(sent.path("deliveryKey").asString()).isEqualTo("ABC-42/acceptance-passed/k1/chat");
    assertThat(sent.path("attempt").asInt()).isEqualTo(1);
    assertThat(sent.path("test").asBoolean(true)).isFalse();
    assertThat(sent.path("placeholders").path("request").asString()).isEqualTo("http://r/42");
  }

  @Test
  @Tag("scenario:notification-routing/a-point-is-sent")
  void leavesTitleAndTextOutWhenTheRouteSetsNone() {
    channel.deliver(CHAT, new ChannelMessage("acceptance-passed", "ABC-42", null, "", "", FIRST));

    ArgumentCaptor<String> input = ArgumentCaptor.forClass(String.class);
    verify(routing).deliver(any(), any(), input.capture(), any());
    assertThat(new JsonMapper().readTree(input.getValue()).propertyNames())
        .doesNotContain("title", "text");
  }

  @Test
  void givesTitleAndTextWhenTheRouteSetsThem() {
    channel.deliver(
        CHAT, new ChannelMessage("deployed", "ABC-42", null, "Deployed", "ABC-42 is live", FIRST));

    ArgumentCaptor<String> input = ArgumentCaptor.forClass(String.class);
    verify(routing).deliver(any(), any(), input.capture(), any());
    JsonNode sent = new JsonMapper().readTree(input.getValue());
    assertThat(sent.path("title").asString()).isEqualTo("Deployed");
    assertThat(sent.path("text").asString()).isEqualTo("ABC-42 is live");
  }
}
