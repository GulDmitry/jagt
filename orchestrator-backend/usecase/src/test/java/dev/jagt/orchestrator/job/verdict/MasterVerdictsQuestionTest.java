package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsQuestionTest {

  @TempDir private Path root;

  private MasterShip ship;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private StepRelay relay;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    ship = mock(MasterShip.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    state = stateService().withRoot(root).build();
    relay = round.relay(state, mock(), mock());
    reviewPending = round.reviewPending();
    verdicts = round.verdicts(relay, ship, state, new MasterDecisions(mock()), mock());
  }

  @Test
  void putsTheReviewersQuestionToTheHumanThroughTheSessionThatWaitsOnTheAnswer() throws Exception {
    state.putTask("ABC-1", reviewPending);

    Acted moved =
        verdicts.act(
            "ABC-1",
            reviewPending,
            new MasterVerdict(
                ReviewKind.QUESTION,
                List.of(),
                List.of(),
                List.of("Add v3 beside v2, or replace it?"),
                1,
                ""),
            acting);

    assertThat(moved.didMove()).isTrue();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns(AgentReport.QUESTION, taskState -> taskState.standing().report())
        .returns(
            "reviewer: Add v3 beside v2, or replace it?",
            taskState -> taskState.standing().message());
    verify(ship, never()).ship(anyString(), any());
  }

  @Test
  void asksTheSameQuestionOnce() throws Exception {
    state.putTask("ABC-1", reviewPending);
    OriginContext.as(
        ActionOrigin.MASTER,
        () ->
            relay.relay(
                "ABC-1",
                Step.ASKED_HUMAN,
                "The reviewer asked the human: Add v3 beside v2, or replace it?",
                StepRelay.Delivery.CONTEXT,
                SessionStanding.of(reviewPending)));

    Acted moved =
        verdicts.act(
            "ABC-1",
            state.task("ABC-1").orElseThrow(),
            new MasterVerdict(
                ReviewKind.QUESTION,
                List.of(),
                List.of(),
                List.of("Add v3 beside v2, or replace it?"),
                1,
                ""),
            acting);

    assertThat(moved.didMove()).isFalse();
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }
}
