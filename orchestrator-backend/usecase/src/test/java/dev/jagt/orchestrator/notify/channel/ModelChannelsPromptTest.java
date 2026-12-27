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
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelChannelsPromptTest {

  @TempDir private Path root;
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final McpHealth mcp = mock(McpHealth.class);

  @Test
  @Tag("scenario:notification-routing/a-channel-cannot-run")
  void refusesPromptWhoseNameStartsWithNulCharacter() {
    when(paths.configFile()).thenReturn(root.resolve("jagt.yml"));
    ChannelDef chat = channelDef().withKind("model").withPrompt("\0chat.md").build();
    ModelChannels channels =
        new TestModelChannelsBuilder(
                chat, paths, new ChannelServers(AssistantProperties.empty(), mcp))
            .build();

    Resolved resolved = channels.of("chat");

    assertThat(resolved.settings()).isNull();
    assertThat(resolved.faults()).extracting(Fault::setting).containsExactly("prompt");
  }
}
