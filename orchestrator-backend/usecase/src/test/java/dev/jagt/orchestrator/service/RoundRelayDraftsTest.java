package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.TestReviewAnswerBuilder.reviewAnswer;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.SessionBrief;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoundRelayDraftsTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final FakeClock clock = new FakeClock();
  private final TaskStops relayingStops = mock(TaskStops.class);
  private final ThreadAuthors authors = mock(ThreadAuthors.class);
  private StateService state;
  private CaseDoor door;
  private SessionBrief brief;
  private StepRelay steps;

  @BeforeEach
  void setUp() throws Exception {
    state = stateService().withRoot(root).build();
    door =
        caseDoor()
            .withRoot(root)
            .build(state, taskStops().withRoot(root).build(state, clock), clock);
    brief = new SessionBrief(orchestratorPaths().withRoot(root).build());
    steps = stepRelay().withRoot(root).build(state, sessions, mock(SessionTyping.class), clock);
    Files.createDirectories(root.resolve("roles/session"));
    when(relayingStops.round(anyString(), any(), anyString(), anyString()))
        .thenReturn(TaskStops.Relay.RELAY);
    when(relayingStops.sinceLast(anyString(), any())).thenReturn("");
    when(relayingStops.tag(any(), anyString())).thenReturn("");
  }

  @Test
  void relaysTheThreadsAsDraftsAndCountsThem() throws Exception {
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
    RoundRelay relay = new RoundRelay(relayingStops, steps, door, brief, authors);

    SweepResult result =
        relay.relay(
            "ABC-42",
            RoundSource.REQUEST,
            "http://mr/api, http://mr/web",
            reviewAnswer()
                .withStatus("success")
                .withDiscussion(
                    new ReviewFacts.Discussion(
                        List.of("[api] http://mr/api#note_1", "[web] http://mr/web#note_2"),
                        List.of(),
                        List.of()))
                .build()
                .facts()
                .orElseThrow(),
            "success",
            "");

    assertThat(result.message()).contains("2 thread(s) relayed");
    verify(sessions).relayFresh(eq("ABC-42"), contains("review_replies.md"));
  }

  @Test
  void relaysTheThreadsWithoutTheChecksWhileTheAgentsQuestionAboutThemStands() throws Exception {
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
    RoundRelay relay = new RoundRelay(relayingStops, steps, door, brief, authors);
    when(relayingStops.asking("ABC-42")).thenReturn(true);

    relay.relay(
        "ABC-42",
        RoundSource.REQUEST,
        "http://mr/api, http://mr/web",
        reviewAnswer()
            .withStatus("failed")
            .withFailure("unit-tests\nCartTest failed")
            .withDiscussion(
                new ReviewFacts.Discussion(
                    List.of("[api] http://mr/api#note_1", "[web] http://mr/web#note_2"),
                    List.of(),
                    List.of()))
            .build()
            .facts()
            .orElseThrow(),
        "failed",
        "");

    verify(sessions)
        .relayFresh(
            eq("ABC-42"),
            argThat(sent -> sent.contains("review_replies.md") && !sent.contains("Checks:")));
  }

  @Test
  void reportsRoundUnchangedWhileTheSessionHoldsTheTurnItOpened() throws Exception {
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    RoundRelay relay = new RoundRelay(relayingStops, steps, door, brief, authors);
    state.putTask("ABC-42", TaskState.builder("proj", "/wt", TaskStatus.CI_POLLING).build());
    ReviewFacts round =
        reviewAnswer()
            .withStatus("success")
            .withDiscussion(
                new ReviewFacts.Discussion(
                    List.of("reviewer (a.kt:3): drop the cache"), List.of(), List.of()))
            .build()
            .facts()
            .orElseThrow();
    relay.relay("ABC-42", RoundSource.REQUEST, "http://mr/1", round, "success", "");

    SweepResult again =
        relay.relay("ABC-42", RoundSource.REQUEST, "http://mr/1", round, "success", "");

    assertThat(again.kind()).isEqualTo(SweepResult.Kind.UNCHANGED);
    assertThat(again.message()).contains("unchanged since the last round the agent answered");
  }
}
