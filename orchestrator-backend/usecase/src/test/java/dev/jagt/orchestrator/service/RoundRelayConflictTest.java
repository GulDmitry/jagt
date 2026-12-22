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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundRelayConflictTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final ReviewFacts noted =
      reviewAnswer()
          .withStatus("running")
          .withDiscussion(
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_9\nlee: why?"), List.of(), List.of(), 0))
          .build()
          .facts()
          .orElseThrow();
  private StateService state;
  private RoundRelay relay;

  @BeforeEach
  void setUp() throws Exception {
    FakeClock clock = new FakeClock();
    state = stateService().withRoot(root).build();
    StopDoors stops = taskStops().withRoot(root).doors(state, clock);
    StepDoors steps =
        stepRelay().withRoot(root).doors(state, sessions, mock(SessionTyping.class), clock);
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    relay =
        new RoundRelay(
            stops,
            steps,
            caseDoor().withRoot(root).build(state, stops, clock),
            new SessionBrief(orchestratorPaths().withRoot(root).build()),
            mock(ThreadAuthors.class));
  }

  @ParameterizedTest
  @CsvSource({"2, 1, 1, 0", "0, 3, 0, 1"})
  void relaysTheRoundBelowTheConflictBriefOnlyWhilePathsRemainUnmerged(
      int unmerged, int staged, int below, int fresh) {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .build()
            .withWork(w ->
                w.withDeployment(
                    new Deployment(1, List.of(Deployment.Target.of("proj", "dev")), 0, null)
                        .withTarget(
                            "proj",
                            target ->
                                target.withConflict(
                                    Conflict.of(Deployment.Cause.MERGE, 1)
                                        .seen(new Conflict.Progress(unmerged, staged, "d"), 2))))));

    SweepResult result =
        relay.relay(
            "ABC-42",
            RoundSource.REQUEST,
            "https://host/mr/1",
            noted,
            dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
            "running");

    assertThat(result.kind()).isEqualTo(SweepResult.Kind.RELAYED);
    verify(sessions, times(below)).relayUnderFresh(eq("ABC-42"), anyString());
    verify(sessions, times(fresh)).relayFresh(eq("ABC-42"), anyString());
  }
}
