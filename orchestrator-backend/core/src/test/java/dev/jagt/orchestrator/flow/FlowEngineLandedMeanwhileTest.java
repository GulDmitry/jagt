package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Standing;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class FlowEngineLandedMeanwhileTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final ReducingStore stateService = mock(ReducingStore.class);

  private final AgentPresence sessions = mock(AgentPresence.class);

  @ParameterizedTest
  @Tag("scenario:task-flow/a-status-lands-while-a-verb-runs")
  @CsvSource({
    "DEPLOY, CI_POLLING, CONFLICT, APPROVED, 1999, DEPLOY_CONFLICT, it ended",
    "DEPLOY, CI_POLLING, CONFLICT, REVIEWED, 1999, DEPLOY_CONFLICT, it ended",
    "DEPLOY, CI_POLLING, CONFLICT, CI_FAILED, 1999, DEPLOY_CONFLICT, it ended",
    "DEPLOY, CI_POLLING, OK, APPROVED, 1999, DEPLOYED, it ended",
    "DEPLOY, CI_POLLING, OK, REVIEWED, 1999, DEPLOYED, it ended",
    "DEPLOY, CI_POLLING, OK, CI_FAILED, 1999, DEPLOYED, it ended",
    "REVERT, DEPLOYED, OK, DEPLOY_CONFLICT, 1999, REVERTED, it ended",
    "REVERT, DEPLOY_CONFLICT, OK, DEPLOYED, 1999, REVERTED, it ended",
    "REVERT, DEPLOYED, OK, DEPLOY_CONFLICT, 3000, REVERTED, it ended",
    "DEPLOY, CI_POLLING, CONFLICT, CI_POLLING, 2000, DEPLOY_CONFLICT, it ended",
    "DEPLOY, CI_POLLING, OK, CI_FAILED, 2000, CI_FAILED, landed meanwhile",
    "REVERT, DEPLOYED, OK, IN_PROGRESS, 3000, IN_PROGRESS, landed meanwhile",
    "DEPLOY, REVIEW_PENDING, OK, IN_PROGRESS, 1999, IN_PROGRESS, landed meanwhile",
    "SHIP, CI_POLLING, RELAYED, CI_FAILED, 1999, CI_FAILED, landed meanwhile"
  })
  void landsTheOutcomeUnlessWhatLandedMeanwhileOutlivesIt(
      TaskAction verb,
      TaskStatus pressedAt,
      Outcome.Kind ended,
      TaskStatus meanwhile,
      long reportedAt,
      TaskStatus expected,
      String line) {
    TaskState pressed =
        TaskStateBuilder.of("proj", "/wt", pressedAt)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/1")))
            .build();
    when(stateService.canonicalTaskId("ABC-1")).thenReturn("ABC-1");
    when(stateService.task("ABC-1")).thenReturn(Optional.of(pressed));
    Outcome outcome = new Outcome(ended, "ABC-1", "it ended", AgentReport.PLAIN, null);
    FlowEngine engine =
        TestFlowEngineBuilder.engine()
            .build(
                stateService,
                sessions,
                new Capabilities(List.of(new FixedCapability(verb, outcome)), List.of()));
    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write = ArgumentCaptor.captor();

    engine.run("ABC-1", verb);

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState landed =
        pressed
            .withStatus(meanwhile, "landed meanwhile", 2_000)
            .withWork(w -> w.withSession(w.session().withReportedAt(reportedAt)));
    Standing written = write.getValue().apply(reducer, landed).standing();
    assertThat(written.status()).isEqualTo(expected);
    assertThat(written.message()).isEqualTo(line);
  }

  private static final class FixedCapability implements TaskCapability {
    private final TaskAction action;
    private final Outcome outcome;

    FixedCapability(TaskAction action, Outcome outcome) {
      this.action = action;
      this.outcome = outcome;
    }

    @Override
    public TaskAction action() {
      return action;
    }

    @Override
    public Outcome run(String taskId) {
      return outcome;
    }
  }
}
