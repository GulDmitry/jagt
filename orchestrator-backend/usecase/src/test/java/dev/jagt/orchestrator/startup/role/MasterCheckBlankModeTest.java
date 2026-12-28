package dev.jagt.orchestrator.startup.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.master.MasterBriefs;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterCheckBlankModeTest {

  @TempDir private Path root;

  @ParameterizedTest
  @CsvSource({
    "off, '', orchestrator.roles.master.mode",
    "off, '  ', orchestrator.roles.master.mode",
    "'', off, orchestrator.tracker.mode"
  })
  @Tag("scenario:startup/a-blank-mode-is-refused")
  void refusesBlankModeNamingTheKeyAndTheQuotedOff(String tracker, String mode, String key) {
    ConfigService configService = mock(ConfigService.class);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(TrackerConfig.defaults().withMode(tracker))
                .withArbiter(new ArbiterConfig(mode, null, null, List.of(), null)));
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine());
    MasterCheck check =
        new MasterCheck(
            configService,
            new MasterBriefs(paths, new SessionBrief(paths)),
            mock(AgentRuntime.class),
            UsageLimitsProperties.defaults());

    List<Problem> problems = check.problems();

    assertThat(problems)
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo(key);
          assertThat(problem.text()).contains("\"off\"");
        });
  }
}
