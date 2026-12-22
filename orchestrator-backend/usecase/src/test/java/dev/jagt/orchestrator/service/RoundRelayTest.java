package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.TestReviewAnswerBuilder.reviewAnswer;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoundRelayTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final FakeClock clock = new FakeClock();
  private final ReviewFacts noted =
      reviewAnswer()
          .withStatus("running")
          .withDiscussion(
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_9\nlee: why?"), List.of(), List.of(), 0))
          .build()
          .facts()
          .orElseThrow();
  private final ThreadAuthors authors = mock(ThreadAuthors.class);
  private StateService state;
  private StopDoors stops;
  private CaseDoor door;
  private SessionBrief brief;
  private StepDoors steps;

  @BeforeEach
  void setUp() throws Exception {
    state = stateService().withRoot(root).build();
    stops = taskStops().withRoot(root).doors(state, clock);
    door = caseDoor().withRoot(root).build(state, stops, clock);
    brief = new SessionBrief(orchestratorPaths().withRoot(root).build());
    steps = stepRelay().withRoot(root).doors(state, sessions, mock(SessionTyping.class), clock);
    Files.createDirectories(root.resolve("roles/session"));
  }

  @Test
  void relaysNoRoundIdenticalToTheLastOneWhenAnotherInstructionOverwroteTheContextFileBetween()
      throws Exception {
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    RoundRelay relay = new RoundRelay(stops, steps, door, brief, authors);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
    ReviewFacts round =
        reviewAnswer()
            .withStatus("running")
            .withDiscussion(
                new ReviewFacts.Discussion(
                    List.of("https://host/mr/1#note_1\nbot: rename x"), List.of(), List.of(), 0))
            .build()
            .facts()
            .orElseThrow();
    var ids = dev.jagt.orchestrator.task.observe.RoundIds.forTree("thread_1");
    relay.relay("ABC-42", RoundSource.REQUEST, "https://host/mr/1", round, ids, "running");

    SweepResult again =
        relay.relay("ABC-42", RoundSource.REQUEST, "https://host/mr/1", round, ids, "running");

    assertThat(again.kind()).isEqualTo(SweepResult.Kind.UNCHANGED);
    verify(sessions, times(1)).relayFresh(eq("ABC-42"), anyString());
  }

  @Test
  void relaysNothingWhileTheAgentsQuestionStandsAndTheChecksAreRed() throws Exception {
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    RoundRelay relay = new RoundRelay(stops, steps, door, brief, authors);
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .build());

    SweepResult result =
        relay.relay(
            "ABC-42",
            RoundSource.REQUEST,
            "https://host/mr/1",
            reviewAnswer()
                .withStatus("failed")
                .withFailure("unit-tests\nCartTest failed")
                .withDiscussion(new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))
                .build()
                .facts()
                .orElseThrow(),
            dev.jagt.orchestrator.task.observe.RoundIds.unread(
                dev.jagt.orchestrator.task.observe.Observation.Cause.FAILED),
            "failed");

    assertThat(result.kind()).isEqualTo(SweepResult.Kind.PENDING);
    verify(sessions, never()).relayFresh(anyString(), anyString());
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
  }

  @Test
  void relaysNothingIntoTaskJagtStopped() throws Exception {
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    RoundRelay relay = new RoundRelay(stops, steps, door, brief, authors);
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.SHIPS, 1L, "5 ships")))
            .build());

    SweepResult result =
        relay.relay(
            "ABC-42",
            RoundSource.REQUEST,
            "https://host/mr/1",
            noted,
            dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
            "running");

    assertThat(result.kind()).isEqualTo(SweepResult.Kind.STOPPED);
    verify(sessions, never()).relayFresh(anyString(), anyString());
  }

  @Test
  void relaysNoRoundWhereNoCaseSendsItsStepsAtTheTasksStatus() throws Exception {
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    RoundRelay relay = new RoundRelay(stops, steps, door, brief, authors);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).build());

    SweepResult result =
        relay.relay(
            "ABC-42",
            RoundSource.REQUEST,
            "https://host/mr/1",
            noted,
            dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
            "running");

    assertThat(result.kind()).isEqualTo(SweepResult.Kind.REFUSED);
    verify(sessions, never()).relayFresh(anyString(), anyString());
  }
}
