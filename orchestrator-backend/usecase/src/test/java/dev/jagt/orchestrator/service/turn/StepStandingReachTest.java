package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StepStandingReachTest {

  @TempDir private Path root;

  private final FakeClock fixed = new FakeClock();
  private StateService state;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
  }

  @Test
  void namesTheLostReachHoldingTheShipStepThatGoesThroughTheCodeHost() {
    ReachLedger ledger = new ReachLedger();
    ledger.lost(new ReachLost("gh", "git.example.test", List.of(), "token rejected"));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(
                List.of(new TaskRepo("proj", "/wt", "https://git.example.test/team/app.git", null)))
            .build());
    StepStanding held = stepRelay().standing(state, fixed, ledger);

    assertThat(held.waitingOn("ABC-42", Step.SHIP)).isPresent();
  }
}
