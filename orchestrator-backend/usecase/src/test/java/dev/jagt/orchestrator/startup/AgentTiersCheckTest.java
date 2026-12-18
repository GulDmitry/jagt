package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.testing.TestCliDriverBuilder.cliDriver;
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

class AgentTiersCheckTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);

  @BeforeEach
  void driverAccepting() {
    when(agentRuntime.cli()).thenReturn("claude");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.efforts()).thenReturn(List.of("medium", "high"));
  }

  @Test
  void acceptsRungsTheDriverAccepts() {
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
                                null))));
    assertThat(
            new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems())
        .isEmpty();
  }

  @Test
  void acceptsBlankKeysAsTheCliDefault() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(null, List.of(new Rung("", "", "")), null))));
    assertThat(
            new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems())
        .isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          claude | gpt    | high    | orchestrator.agent.tiers[1].model  | [opus, sonnet]
          gemini | sonnet | high    | orchestrator.agent.tiers[1].cli    | [codex, claude]
          claude | sonnet | extreme | orchestrator.agent.tiers[1].effort | [medium, high]
          """)
  void refusesSecondRungKeyTheDriverRejectsNamingItAndTheAcceptedValues(
      String cli, String model, String effort, String key, String accepted) {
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
                                    new Rung(cli, model, effort)),
                                null))));
    AgentRuntime codex = mock(AgentRuntime.class);
    when(codex.cli()).thenReturn("codex");
    CliDrivers drivers = new CliDrivers(List.of(cliDriver("codex").withIdentity(codex).build()));
    List<Problem> problems = new AgentTiersCheck(configService, agentRuntime, drivers).problems();

    assertThat(problems).extracting(Problem::key).containsExactly(key);
    assertThat(problems.getFirst().text()).contains(accepted);
  }

  @Test
  void acceptsRungNamingAnotherCliWithDriver() {
    AgentRuntime codex = mock(AgentRuntime.class);
    when(codex.cli()).thenReturn("codex");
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
                                    new Rung("codex", "", "")),
                                null))));
    CliDrivers drivers = new CliDrivers(List.of(cliDriver("codex").withIdentity(codex).build()));

    assertThat(new AgentTiersCheck(configService, agentRuntime, drivers).problems()).isEmpty();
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

  @ParameterizedTest
  @CsvSource({"''", "claude"})
  void checksRunningCliRungModelAgainstTheModelsWritten(String cli) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(
                                List.of("haiku"), List.of(new Rung(cli, "haiku", "")), null))));

    assertThat(
            new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems())
        .isEmpty();
  }

  @Test
  void refusesBlankCliRungModelTheRunningCliDoesNotAccept() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(null, List.of(new Rung("", "gpt", "")), null))));

    assertThat(
            new AgentTiersCheck(configService, agentRuntime, new CliDrivers(List.of())).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.agent.tiers[0].model");
  }

  @Test
  void checksOtherCliRungModelAgainstItsOwnDriverNotTheModelsWritten() {
    AgentRuntime codex = mock(AgentRuntime.class);
    when(codex.cli()).thenReturn("codex");
    when(codex.models()).thenReturn(List.of("gpt"));
    when(codex.efforts()).thenReturn(List.of());
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSelection(
                            new AgentConfig.Models(
                                List.of("haiku"),
                                List.of(
                                    new Rung("claude", "haiku", ""), new Rung("codex", "gpt", "")),
                                null))));
    CliDrivers drivers = new CliDrivers(List.of(cliDriver("codex").withIdentity(codex).build()));

    assertThat(new AgentTiersCheck(configService, agentRuntime, drivers).problems()).isEmpty();
  }
}
