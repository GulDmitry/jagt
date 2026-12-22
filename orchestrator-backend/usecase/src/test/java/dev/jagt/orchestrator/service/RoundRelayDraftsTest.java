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

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.RoundVerdicts;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.task.TaskStateBuilder;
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
  private final RoundVerdicts relayingStops = mock(RoundVerdicts.class);
  private RoundRelay relay;
  private final ThreadAuthors authors = mock(ThreadAuthors.class);
  private StateService state;

  @BeforeEach
  void setUp() throws Exception {
    state = stateService().withRoot(root).build();
    CaseDoor door =
        caseDoor()
            .withRoot(root)
            .build(state, taskStops().withRoot(root).doors(state, clock), clock);
    SessionBrief brief = new SessionBrief(orchestratorPaths().withRoot(root).build());
    StepDoors steps =
        stepRelay().withRoot(root).doors(state, sessions, mock(SessionTyping.class), clock);
    Files.createDirectories(root.resolve("roles/session"));
    relay =
        new RoundRelay(
            taskStops().withRoot(root).doors(state, clock, relayingStops),
            steps,
            door,
            brief,
            authors);
    when(relayingStops.round(anyString(), any(), any(), anyString()))
        .thenReturn(RoundVerdicts.Relay.RELAY);
    when(relayingStops.sinceLast(anyString(), any())).thenReturn("");
    when(relayingStops.tag(any())).thenReturn("");
  }

  @Test
  void relaysTheThreadsAsDraftsAndCountsThem() throws Exception {
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));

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
                        List.of(),
                        0))
                .build()
                .facts()
                .orElseThrow(),
            dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
            "success");

    assertThat(result.message()).contains("2 thread(s) relayed");
    verify(sessions).relayFresh(eq("ABC-42"), contains("review_replies.md"));
  }

  @Test
  void relaysTheThreadsWithoutTheChecksWhileTheAgentsQuestionAboutThemStands() throws Exception {
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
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
                    List.of(),
                    0))
            .build()
            .facts()
            .orElseThrow(),
        dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
        "failed");

    verify(sessions)
        .relayFresh(
            eq("ABC-42"),
            argThat(sent -> sent.contains("review_replies.md") && !sent.contains("Checks:")));
  }

  @Test
  void reportsRoundUnchangedWhileTheSessionHoldsTheTurnItOpened() throws Exception {
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
    ReviewFacts round =
        reviewAnswer()
            .withStatus("success")
            .withDiscussion(
                new ReviewFacts.Discussion(
                    List.of("reviewer (a.kt:3): drop the cache"), List.of(), List.of(), 0))
            .build()
            .facts()
            .orElseThrow();
    var ids = dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1");
    relay.relay("ABC-42", RoundSource.REQUEST, "http://mr/1", round, ids, "success");

    SweepResult again =
        relay.relay("ABC-42", RoundSource.REQUEST, "http://mr/1", round, ids, "success");

    assertThat(again.kind()).isEqualTo(SweepResult.Kind.UNCHANGED);
    assertThat(again.message()).contains("unchanged since the last round the agent answered");
  }
}
