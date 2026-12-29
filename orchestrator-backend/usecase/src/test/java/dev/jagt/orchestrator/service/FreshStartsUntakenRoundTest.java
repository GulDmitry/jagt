package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.ShipReadiness;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.session.OfferedModels;
import dev.jagt.orchestrator.service.worktree.TaskSpecs;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.review.Untaken;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsUntakenRoundTest {

  private static final String ROUND = "ROUND: answer note 105840";
  private static final String ANSWER = "took round a1b2c3d4";

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();

  private StateService state;
  private SessionRelay relay;
  private UnansweredFindings findings;

  @BeforeEach
  void worldOverTaskHoldingUntakenRound() throws Exception {
    state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
    HandBackDue handBackDue =
        new HandBackDue(host.changes(), mock(TaskSpecs.class), mock(OfferedModels.class));
    CodeReviewSettings settings = mock(CodeReviewSettings.class);
    when(settings.holdsTheUnreadShip()).thenReturn(false);
    findings =
        new UnansweredFindings(
            state, handBackDue, settings, host.changes(), mock(ShipReadiness.class));
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .round(rb ->
                rb.untaken(new Untaken("a1b2c3d4e5f60718", List.of("105840"), ROUND))
                    .trail(
                        new RoundTrail(
                            List.of(
                                new RoundTrail.Round(
                                    1_000, 1, "d1", RoundKey.stored("thread t1 105840"))),
                            0)))
            .build());
  }

  @Test
  void aFreshStartEndsTheReadFileWithTheRelayedRoundAndTheAnswerTakesIt() throws Exception {
    assertThat(findings.awaiting("ABC-1")).isPresent();

    relay.relayFresh("ABC-1", ROUND);

    assertThat(Files.readString(root.resolve("task_context.md")))
        .contains("## Carried from the previous session")
        .endsWith(ROUND);

    state.updateTask("ABC-1", task -> task.withRound(r -> r.answeredBy(ANSWER)));
    Files.writeString(
        root.resolve("review_replies.md"), "## http://mr/1#note_105840\nFIXED - Done.\n");

    assertThat(state.task("ABC-1").orElseThrow().round().untaken()).isNull();
    assertThat(findings.awaiting("ABC-1")).isEmpty();
  }
}
