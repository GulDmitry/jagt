package dev.jagt.orchestrator.adapter;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.flows.TestAcceptanceRoleSettingsBuilder;
import dev.jagt.orchestrator.adapter.worktree.CredentialChecks;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectProgramsReachTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final ReachLedger reach = new ReachLedger();
  private final CodeHostReachProbe codeHosts = mock(CodeHostReachProbe.class);
  private final CredentialChecks credentials =
      new CredentialChecks(configService, mock(Processes.class), reach, new FakeClock());

  @Test
  void headNamesProjectAndProgramWhereVerifyCommandNamesOneTheImageLacks() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject()
                            .withVerifyCommand(List.of("no-such-build-tool", "test"))
                            .build())));

    new ProjectProgramsReach(configService, new RoleKits(List.of()), reach, credentials, codeHosts)
        .run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.driver()).isEqualTo("verifyCommand");
          assertThat(lost.said())
              .contains("shop", "no-such-build-tool", "Extend the image (docs/server.md)");
        });
  }

  @Test
  void headNamesTheProgramWhereSetupCommandNamesOneTheImageLacks() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject().withSetupCommand(List.of("no-such-installer")).build())));

    new ProjectProgramsReach(configService, new RoleKits(List.of()), reach, credentials, codeHosts)
        .run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> assertThat(lost.driver()).isEqualTo("setupCommand"));
  }

  @Test
  void headNamesTheProgramWhereInstallCommandNamesOneTheImageLacks() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject().withInstallCommand(List.of("no-such-installer")).build())));

    new ProjectProgramsReach(configService, new RoleKits(List.of()), reach, credentials, codeHosts)
        .run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> assertThat(lost.driver()).isEqualTo("installCommand"));
  }

  @Test
  void headNamesTheProgramWhereTeardownCommandNamesOneTheImageLacks() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject()
                            .withTeardownCommand(List.of("no-such-tool", "down"))
                            .build())));

    new ProjectProgramsReach(configService, new RoleKits(List.of()), reach, credentials, codeHosts)
        .run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.driver()).isEqualTo("teardownCommand");
          assertThat(lost.said()).contains("shop", "no-such-tool");
        });
  }

  @Test
  void headClearsOnTheFirstReadThatFindsTheProgram() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject()
                            .withVerifyCommand(List.of("no-such-build-tool", "test"))
                            .build())),
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject().withVerifyCommand(List.of("git", "status")).build())));
    ProjectProgramsReach programs =
        new ProjectProgramsReach(
            configService, new RoleKits(List.of()), reach, credentials, codeHosts);
    programs.run();

    programs.run();

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void headSaysNothingWhereProgramIsInstalledPathedOrAbsent() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject().withVerifyCommand(List.of("git", "status")).build(),
                        "wrapped",
                        shopProject().withVerifyCommand(List.of("./no-such-wrapper")).build(),
                        "bare",
                        shopProject().build())));

    new ProjectProgramsReach(configService, new RoleKits(List.of()), reach, credentials, codeHosts)
        .run();

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void headNamesRoleAndProgramWhereAcceptanceFlowsNeedProgramTheImageLacks(@TempDir Path root)
      throws Exception {
    var kits =
        TestAcceptanceRoleSettingsBuilder.acceptanceRoleSettings()
            .withRoot(root)
            .build(mock(AgentTranscript.class), mock(ActStops.class));
    Files.writeString(
        root.resolve("roles/acceptance/role.yml"),
        "flows: {driver: playwright, path: /f, command: [no-such-npx, playwright, test]}\n");
    when(configService.load()).thenReturn(ConfigFile.defaults());

    new ProjectProgramsReach(configService, kits, reach, credentials, codeHosts).run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> assertThat(lost.said()).contains("acceptance", "no-such-npx"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "flows: {driver: none, command: [no-such-npx]}",
        "flows: {driver: playwright, path: /f, command: [git, status]}"
      })
  void headSaysNothingWhereAcceptanceFlowsAreOffOrTheirProgramIsInstalled(
      String written, @TempDir Path root) throws Exception {
    var kits =
        TestAcceptanceRoleSettingsBuilder.acceptanceRoleSettings()
            .withRoot(root)
            .build(mock(AgentTranscript.class), mock(ActStops.class));
    Files.writeString(root.resolve("roles/acceptance/role.yml"), written + "\n");
    when(configService.load()).thenReturn(ConfigFile.defaults());

    new ProjectProgramsReach(configService, kits, reach, credentials, codeHosts).run();

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void headNamesTheCheckWhereProjectCredentialCheckFails() {
    Processes processes = mock(Processes.class);
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(1, "", ""));
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject()
                            .withCredentialChecks(
                                List.of(
                                    new ProjectConfig.CredentialCheck(
                                        "npm registry",
                                        List.of("npm", "view", "@abc/lib"),
                                        "npm login")))
                            .build())));

    new ProjectProgramsReach(
            configService,
            new RoleKits(List.of()),
            reach,
            new CredentialChecks(configService, processes, reach, new FakeClock()),
            codeHosts)
        .run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> assertThat(lost.said()).contains("shop", "npm registry", "npm login"));
  }

  @Test
  void readsTheCodeHostWhoseReachIsLost() {
    when(configService.load()).thenReturn(ConfigFile.defaults());

    new ProjectProgramsReach(configService, new RoleKits(List.of()), reach, credentials, codeHosts)
        .run();

    verify(codeHosts).readStanding();
  }
}
