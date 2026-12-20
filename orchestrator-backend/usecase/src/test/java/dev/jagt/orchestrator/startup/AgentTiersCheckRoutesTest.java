package dev.jagt.orchestrator.startup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.AgentConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AgentTiersCheckRoutesTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);

  @BeforeEach
  void driverAccepting() {
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.cli()).thenReturn("claude");
    when(agentRuntime.efforts()).thenReturn(List.of("medium", "high"));
  }

  @Test
  void refusesRouteToMissingRungNamingItsKey() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(
                                null,
                                List.of(new Rung("claude", "sonnet", "medium")),
                                Map.of("chore", 2)))));

    List<Problem> problems =
        new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems();

    assertThat(problems)
        .extracting(Problem::key)
        .containsExactly("orchestrator.agent.routes.chore");
  }

  @ParameterizedTest
  @CsvSource({"1", "2"})
  void acceptsRouteToAnyOfTheRungs(int number) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(
                                null,
                                List.of(
                                    new Rung("claude", "sonnet", "medium"),
                                    new Rung("claude", "opus", "high")),
                                Map.of("chore", number)))));

    assertThat(
            new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems())
        .isEmpty();
  }

  @Test
  void refusesRouteBelowTheFirstRung() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(
                                null,
                                List.of(new Rung("claude", "sonnet", "medium")),
                                Map.of("chore", 0)))));

    assertThat(
            new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.agent.routes.chore");
  }
}
