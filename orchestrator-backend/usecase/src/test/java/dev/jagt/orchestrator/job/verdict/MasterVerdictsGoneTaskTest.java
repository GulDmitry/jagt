package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterVerdictsGoneTaskTest {

  @TempDir private Path root;

  @ParameterizedTest
  @CsvSource({"NOT_READY,REVIEW_PENDING", "QUESTION,REVIEW_PENDING"})
  void movesNothingOfTaskThatIsGoneFromTheState(ReviewKind kind, TaskStatus status)
      throws Exception {
    StateService state = stateService().withRoot(root).build();
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    MasterVerdicts verdicts =
        round.verdicts(
            state,
            mock(SessionRelay.class),
            mock(SessionTyping.class),
            mock(MasterShip.class),
            new MasterDecisions(mock(WorktreeChanges.class)),
            mock(AgentStatusReports.class));
    TaskState task =
        TaskStateBuilder.of("proj", root.toString(), status).ticket(tb -> tb.alias("a1")).build();

    Acted moved =
        verdicts.act(
            "ABC-1",
            task,
            new MasterVerdict(
                kind,
                List.of(
                    new RoleFinding(
                        "developer",
                        new Finding("Foo.java", "wrong", "", "blocking", "", "behaviour"))),
                List.of(),
                List.of(),
                1,
                ""),
            round.acting());

    assertThat(moved.didMove()).isFalse();
  }
}
