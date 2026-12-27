package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.notify.channel.ModelChannels.Resolved;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Fault;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ModelChannelsTest {

  @TempDir private Path root;
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final McpHealth mcp = mock(McpHealth.class);

  @BeforeEach
  void jagtYmlSitsInTheRoot() throws IOException {
    when(paths.configFile()).thenReturn(root.resolve("jagt.yml"));
    Files.writeString(root.resolve("chat.md"), "Post it.");
  }

  @Test
  void readsEverySettingWithThePromptBesideJagtYml() {
    ChannelDef chat =
        channelDef()
            .withKind("model")
            .withPrompt("chat.md")
            .withTools(List.of("browser"))
            .withTimeout("10m")
            .withModel("sonnet")
            .withEffort("high")
            .build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    Resolved resolved = channels.of("chat");

    assertThat(resolved.faults()).isEmpty();
    assertThat(resolved.settings())
        .isEqualTo(
            new ModelSettings(
                root.resolve("chat.md"),
                List.of("browser"),
                Duration.ofMinutes(10),
                "sonnet",
                "high"));
  }

  @Test
  void waitsFiveMinutesWhenNoTimeoutIsWritten() {
    ChannelDef chat = channelDef().withKind("model").withPrompt("chat.md").build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    assertThat(channels.of("chat").settings())
        .extracting(ModelSettings::timeout)
        .isEqualTo(Duration.ofMinutes(5));
  }

  @Test
  @Tag("scenario:notification-routing/a-channel-cannot-run")
  void refusesPromptThatIsNoFileBesideJagtYml() {
    ChannelDef chat = channelDef().withKind("model").withPrompt("gone.md").build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    Resolved resolved = channels.of("chat");

    assertThat(resolved.settings()).isNull();
    assertThat(resolved.faults()).extracting(Fault::setting).containsExactly("prompt");
  }

  @Test
  @Tag("scenario:notification-routing/a-channel-cannot-run")
  void refusesChannelWithNoPrompt() {
    ChannelDef chat = channelDef().withKind("model").build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    assertThat(channels.of("chat").faults()).extracting(Fault::setting).containsExactly("prompt");
  }

  @ParameterizedTest
  @ValueSource(strings = {"soon", "0s"})
  @Tag("scenario:notification-routing/a-channel-cannot-run")
  void refusesTimeoutThatIsNoDurationAboveZero(String timeout) {
    ChannelDef chat =
        channelDef().withKind("model").withPrompt("chat.md").withTimeout(timeout).build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    assertThat(channels.of("chat").faults()).extracting(Fault::setting).containsExactly("timeout");
  }

  @Test
  @Tag("scenario:notification-routing/a-channel-cannot-run")
  void namesEveryProblemAtOnce() {
    ChannelDef chat =
        channelDef()
            .withKind("model")
            .withPrompt("gone.md")
            .withTimeout("soon")
            .withTools(List.of(" "))
            .build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    assertThat(channels.faults("chat"))
        .extracting(Fault::setting)
        .containsExactlyInAnyOrder("prompt", "timeout", "tools");
  }

  @Test
  @Tag("scenario:notification-routing/a-channel-cannot-run")
  void refusesServerTheAgentCliDoesNotList() {
    ChannelDef chat =
        channelDef()
            .withKind("model")
            .withPrompt("chat.md")
            .withTools(List.of("browser", "ghost"))
            .build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();
    when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("browser", "wiki")));

    List<Fault> faults = channels.faults("chat");

    assertThat(faults).extracting(Fault::setting).containsExactly("tools");
    assertThat(faults.getFirst().problem()).contains("[ghost]");
  }

  @Test
  void callsNoServerUnknownWhenTheCliListCannotBeRead() {
    ChannelDef chat =
        channelDef().withKind("model").withPrompt("chat.md").withTools(List.of("ghost")).build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();
    when(mcp.servers()).thenReturn(new Reading.Gone<>());

    assertThat(channels.faults("chat")).isEmpty();
  }

  @Test
  void acceptsEveryServerTheAgentCliLists() {
    ChannelDef chat =
        channelDef().withKind("model").withPrompt("chat.md").withTools(List.of("browser")).build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();
    when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("browser", "wiki")));

    assertThat(channels.faults("chat")).isEmpty();
  }
}
