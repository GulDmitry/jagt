package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsShipChecksTest {
  @TempDir private Path root;

  private MasterShip ship;
  private AgentStatusReports statusReports;
  private ConfigFile.ArbiterConfig acting;
  private MasterVerdict ready;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    ship = mock(MasterShip.class);
    statusReports = mock(AgentStatusReports.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    ready = round.ready(1);
    state = stateService().withRoot(root).build();
    verdicts =
        round.verdicts(
            round.relay(state, mock(), mock()),
            ship,
            state,
            new MasterDecisions(mock()),
            statusReports);
  }

  @Test
  void waitsOnTheRequestsChecksWhereTheRequestAlreadyHoldsEverything() throws Exception {
    TaskState shipped =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("proj", root.toString())
                        .withMrUrl("https://gitlab.example/g/p/-/merge_requests/7")))
            .build();
    state.putTask("ABC-1", shipped);
    when(ship.ship("ABC-1", shipped)).thenReturn(ShipResult.HOLDS_EVERYTHING);

    boolean moved = verdicts.act("ABC-1", shipped, ready, acting).didMove();

    assertThat(moved).isTrue();
    verify(statusReports)
        .report(
            eq(TaskStatus.CI_POLLING),
            contains("https://gitlab.example/g/p/-/merge_requests/7"),
            eq("ABC-1"));
  }
}
