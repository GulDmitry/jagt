package dev.jagt.orchestrator.job.refine.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChangeDraft;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.git.ReplayCheckouts;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChangeProofsEmptyDraftTest {

  private static final String NEWEST = "aaaaaaaabbbbbbbbccccccccddddddddeeeeeeee";

  private final Assistants assistants = mock(Assistants.class);
  private final RoutingAssistant routing = mock(RoutingAssistant.class);
  private final ReplayCheckouts checkouts = mock(ReplayCheckouts.class);
  private final ReplayProof proof = mock(ReplayProof.class);
  private final ChangeProofs proofs =
      new ChangeProofs(assistants, checkouts, proof, mock(ChangePrompt.class));
  private final ProjectConfig project = new ProjectConfig("/p", "origin/main", "dev", List.of());
  private final Replay replay = new Replay(List.of("run", "{test}"), 5);
  private final Proposal proposal =
      new Proposal(
          new Cluster(
              "red-lint",
              "other",
              List.of(new ClassedItem("red-lint", "other", 9, "ABC-2", "red", "lint", NEWEST)),
              false,
              ""),
          "check",
          List.of("fitness.yml"));

  @BeforeEach
  void modelIsAskedOnTheNewestCommit() {
    when(assistants.routing()).thenReturn(routing);
    when(checkouts.baseOf(project, NEWEST)).thenReturn("base");
  }

  @ParameterizedTest
  @Tag("scenario:refine-change/the-model-gives-no-change")
  @ValueSource(strings = {"", "  "})
  void failsWithoutReplayWhereTheChangeNamesNoRootCause(String rootCause) {
    when(routing.proposeChange(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChangeDraft(rootCause, "GuardTest", Map.of("fitness.yml", "x"))),
                TokenUsage.NONE));

    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, replay);

    assertThat(answer.failure()).isEqualTo("the change holds no file or no root cause");
    verify(proof, never()).unproven(any(), any(), any(), any());
  }

  @Test
  @Tag("scenario:refine-change/the-model-gives-no-change")
  void failsWithoutReplayWhereTheChangeHoldsNoFile() {
    when(routing.proposeChange(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChangeDraft("a cause", "GuardTest", Map.of())), TokenUsage.NONE));

    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, replay);

    assertThat(answer.failure()).isEqualTo("the change holds no file or no root cause");
    verify(proof, never()).unproven(any(), any(), any(), any());
  }
}
