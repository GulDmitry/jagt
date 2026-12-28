package dev.jagt.orchestrator.service.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SeamMcpServersTest {

  private final ConfigService configService = mock(ConfigService.class);

  @Test
  void namesTheTrackersServerAndEachProjectsCodeHostServerWithTheOwnOverridingTheInstalls() {
    when(configService.load())
        .thenReturn(
            JsonMapper.builder()
                .build()
                .readValue(
                    """
                    {"tracker":{"mcpServer":"acme tracker"},"codeHostMcpServer":"acme gitlab",
                     "projects":{
                       "web":{"path":"/repos/web","baseBranch":"main"},
                       "api":{"path":"/repos/api","baseBranch":"main","codeHostMcpServer":"acme api"}}}\
                    """,
                    ConfigFile.class));

    var required = new SeamMcpServers(configService).all();

    assertThat(required)
        .containsExactly(
            new RequiredMcpServer("tracker", "", "acme tracker"),
            new RequiredMcpServer("codeHost", "api", "acme api"),
            new RequiredMcpServer("codeHost", "web", "acme gitlab"));
  }

  @Test
  void namesTheInstallsCodeHostServerWhereNoProjectIsConfigured() {
    when(configService.load())
        .thenReturn(
            JsonMapper.builder()
                .build()
                .readValue(
                    "{\"codeHostMcpServer\":\"acme gitlab\",\"projects\":{}}", ConfigFile.class));

    var required = new SeamMcpServers(configService).all();

    assertThat(required).containsExactly(new RequiredMcpServer("codeHost", "", "acme gitlab"));
  }

  @Test
  void namesNoServerWhereNoSeamDoes() {
    when(configService.load()).thenReturn(ConfigFile.defaults());

    var required = new SeamMcpServers(configService).all();

    assertThat(required).isEmpty();
  }

  @Test
  void ignoresBlankServerName() {
    when(configService.load())
        .thenReturn(
            JsonMapper.builder()
                .build()
                .readValue(
                    "{\"tracker\":{\"mcpServer\":\" \"},"
                        + "\"codeHostMcpServer\":\"\",\"projects\":{}}",
                    ConfigFile.class));

    var required = new SeamMcpServers(configService).all();

    assertThat(required).isEmpty();
  }
}
