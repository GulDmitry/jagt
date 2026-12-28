package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.job.TestConflictedTaskBuilder.conflictedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RevertCapabilityTest {

  @TempDir private Path root;

  @Tag("scenario:attention/a-status-no-right-names")
  @ParameterizedTest
  @CsvSource({
    "deploy, OK, UNOWNED",
    "replan, OK, none",
    "revert, OK, none",
    "deploy, CONFLICT, none"
  })
  void revertNoRightHoldsStopsTheTaskUnownedNamingReplan(
      String kept, Outcome.Kind ending, String expected) {
    RevertService reverts = mock(RevertService.class);
    ConfigService config = mock(ConfigService.class);
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", conflictedTask().build());
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ArbiterConfig("act", null, null, List.of(kept), null)));
    when(reverts.revert("ABC-42"))
        .thenReturn(new Outcome(ending, "revert ended", null, AgentReport.PLAIN, null));

    new RevertCapability(reverts, config, new OwedStops(state, new FakeClock())).run("ABC-42");

    Optional<TaskStop> stop =
        Optional.ofNullable(state.task("ABC-42").orElseThrow().standing().pendingStop());
    assertThat(stop.map(owed -> owed.trigger().name()).orElse("none")).isEqualTo(expected);
  }
}
