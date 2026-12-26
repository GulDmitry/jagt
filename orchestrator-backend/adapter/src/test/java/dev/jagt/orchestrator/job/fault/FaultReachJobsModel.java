package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.adapter.flows.TestAcceptanceRoleSettingsBuilder.acceptanceRoleSettings;

import dev.jagt.orchestrator.adapter.ChosenCodeHostSignIn;
import dev.jagt.orchestrator.adapter.CodeHostReachProbe;
import dev.jagt.orchestrator.adapter.ProjectProgramsReach;
import dev.jagt.orchestrator.adapter.flows.RoleFolderReach;
import dev.jagt.orchestrator.adapter.worktree.CredentialChecks;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.reach.ReachHold;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeCommands;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/**
 * The five jobs that read jagt's own reach, built through their production constructors over one
 * ledger: a role folder, a project's programs, an MCP config file, a local model endpoint and the
 * agent CLI's MCP servers.
 */
public final class FaultReachJobsModel {

  private static final String JAGT_YML =
      """
      orchestrator:
        roles:
          acceptance:
            enabled: true
        projects:
          shop:
            path: /srv/shop
            baseBranch: origin/main
            verifyCommand: ["no-such-build-tool", "test"]
      """;

  private final ActStops stops = Mockito.mock(ActStops.class);
  private final StateService state = Mockito.mock(StateService.class);
  private final FaultAssistantReachModel assistant = new FaultAssistantReachModel();

  public List<BackgroundJob> build(Path root, FakeCommands commands, FakeClock clock, Reach reach)
      throws IOException {
    RoleKits kits =
        acceptanceRoleSettings()
            .withRoot(root)
            .withJagtYml(JAGT_YML)
            .build(_ -> new Reading.Gone<>(), stops);
    ConfigService config = kits.all().getFirst().settings().config();
    CodeHostReachProbe codeHosts =
        new CodeHostReachProbe(
            reach, new ReachHold(reach), state, new ChosenCodeHostSignIn(config, List.of()));
    return Stream.concat(
            Stream.of(
                new RoleFolderReach(kits, reach),
                new ProjectProgramsReach(
                    config,
                    kits,
                    reach,
                    new CredentialChecks(config, commands, reach, clock),
                    codeHosts)),
            assistant.build(commands, clock, reach).stream())
        .toList();
  }

  public void close() {
    Mockito.framework().clearInlineMock(stops);
    Mockito.framework().clearInlineMock(state);
  }
}
