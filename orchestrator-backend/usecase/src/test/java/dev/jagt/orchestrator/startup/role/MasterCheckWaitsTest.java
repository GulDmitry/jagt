package dev.jagt.orchestrator.startup.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.config.outside.TrackerConfig;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.review.DeployConfig;
import dev.jagt.orchestrator.config.review.ReviewingConfig;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.master.MasterBriefs;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterCheckWaitsTest {

  @TempDir private Path root;

  private MasterBriefs briefs;

  @BeforeEach
  void briefsOverTheTempRoot() {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine());
    briefs = new MasterBriefs(paths, new SessionBrief(paths));
  }

  @ParameterizedTest
  @CsvSource({
    "act, merge, true, true",
    "act, approve, true, false",
    "act, merge, false, false",
    "judge, merge, true, false"
  })
  @Tag("scenario:startup/a-wait-mine-does-not-name")
  void refusesRequiredApprovalMineDoesNotKeep(
      String mode, String mine, boolean requireApproval, boolean refused) {
    ConfigService configService = mock(ConfigService.class);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(TrackerConfig.defaults().withMode("off"))
                .withReviewing(
                    new ReviewingConfig(null, null, null, new DeployConfig(null, requireApproval)))
                .withArbiter(new ArbiterConfig(mode, null, null, List.of(mine), null)));
    MasterCheck check =
        new MasterCheck(
            configService,
            briefs,
            mock(AgentRuntime.class),
            UsageLimitsProperties.defaults().withWakeOnReset(true));

    List<String> keys = check.problems().stream().map(Problem::key).toList();

    assertThat(keys.contains("orchestrator.deploy.requireApproval")).isEqualTo(refused);
  }

  @ParameterizedTest
  @CsvSource({
    "act, merge, false, true",
    "act, lift, false, false",
    "act, merge, true, false",
    "judge, merge, false, false"
  })
  @Tag("scenario:startup/a-wait-mine-does-not-name")
  void refusesUsageLimitStopNoWakeAndNoLiftEnd(
      String mode, String mine, boolean wakeOnReset, boolean refused) {
    ConfigService configService = mock(ConfigService.class);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(TrackerConfig.defaults().withMode("off"))
                .withArbiter(new ArbiterConfig(mode, null, null, List.of(mine), null)));
    MasterCheck check =
        new MasterCheck(
            configService,
            briefs,
            mock(AgentRuntime.class),
            UsageLimitsProperties.defaults().withWakeOnReset(wakeOnReset));

    List<String> keys = check.problems().stream().map(Problem::key).toList();

    assertThat(keys.contains("orchestrator.usage-limits.wake-on-reset")).isEqualTo(refused);
  }

  @Test
  @Tag("scenario:startup/a-misspelled-step")
  void refusesAnUnsetTrackerModeNamingTheKey() {
    ConfigService configService = mock(ConfigService.class);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ArbiterConfig("off", null, null, List.of(), null)));
    MasterCheck check =
        new MasterCheck(
            configService, briefs, mock(AgentRuntime.class), UsageLimitsProperties.defaults());

    List<String> keys = check.problems().stream().map(Problem::key).toList();

    assertThat(keys).containsExactly("orchestrator.tracker.mode");
  }
}
