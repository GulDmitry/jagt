package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Fault;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelChannelsPinnedServersTest {

  private static final String PINNED = "{\"mcpServers\":{\"browser\":{}}}";

  @TempDir private Path root;
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final McpHealth mcp = mock(McpHealth.class);
  private final ChannelDef chat =
      channelDef().withKind("model").withPrompt("chat.md").withTools(List.of("browser")).build();

  @BeforeEach
  void jagtYmlSitsInTheRoot() throws IOException {
    when(paths.configFile()).thenReturn(root.resolve("jagt.yml"));
    Files.writeString(root.resolve("chat.md"), "Post it.");
  }

  @Test
  @Tag("scenario:notification-routing/a-pinned-server-is-checked-as-pinned")
  void acceptsServerThePinnedDeclarationNamesWhateverTheCliLists() {
    ChannelServers servers =
        new ChannelServers(AssistantProperties.empty().withMcpConfig(PINNED), mcp);
    ModelChannels channels = new TestModelChannelsBuilder(chat, paths, servers).build();
    when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("wiki")));

    assertThat(channels.faults("chat")).isEmpty();
  }

  @Test
  @Tag("scenario:notification-routing/a-pinned-server-is-checked-as-pinned")
  void acceptsServerTheChannelDeliveryDeclarationNames() {
    AssistantProperties pinned =
        AssistantProperties.empty()
            .withMcpConfigByKind(Map.of(AssistantCallKind.CHANNEL_DELIVERY, PINNED));
    ModelChannels channels =
        new TestModelChannelsBuilder(chat, paths, new ChannelServers(pinned, mcp)).build();
    when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("wiki")));

    assertThat(channels.faults("chat")).isEmpty();
  }

  @Test
  @Tag("scenario:notification-routing/a-pinned-server-is-checked-as-pinned")
  void refusesServerThePinnedDeclarationLacksEvenWhenTheCliListsIt() {
    AssistantProperties pinned =
        AssistantProperties.empty().withMcpConfig("{\"mcpServers\":{\"wiki\":{}}}");
    ModelChannels channels =
        new TestModelChannelsBuilder(chat, paths, new ChannelServers(pinned, mcp)).build();
    when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("browser", "wiki")));

    assertThat(channels.faults("chat"))
        .containsExactly(
            new Fault("tools", "names [browser], which its run cannot load; it loads [wiki]"));
  }

  @Test
  void callsNoServerUnknownWhenThePinnedDeclarationCannotBeRead() {
    AssistantProperties pinned = AssistantProperties.empty().withMcpConfig("{not json");
    ModelChannels channels =
        new TestModelChannelsBuilder(chat, paths, new ChannelServers(pinned, mcp)).build();
    when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("wiki")));

    assertThat(channels.faults("chat")).isEmpty();
  }
}
