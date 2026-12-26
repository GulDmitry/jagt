package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoundFactsHumanWordsTest {

  private final AgentTranscript runtime = mock(AgentTranscript.class);

  @Test
  void quotesNothingWhereTheAgentRecordFailedToRead(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(runtime.humanSaid(worktree, Set.of(AgentWindows.NUDGE)))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    Optional<List<String>> said =
        new RoundFacts(
                mock(TicketTexts.class),
                mock(WorktreeDiffs.class),
                sessionRoles().withTranscript(runtime).build(),
                mock(ReviewedRounds.class))
            .humanSaid(task);

    assertThat(said).isEmpty();
  }

  @Test
  void quotesNothingWhereTheRuntimeKeepsNoRecord(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(runtime.humanSaid(worktree, Set.of(AgentWindows.NUDGE))).thenReturn(new Reading.Gone<>());

    Optional<List<String>> said =
        new RoundFacts(
                mock(TicketTexts.class),
                mock(WorktreeDiffs.class),
                sessionRoles().withTranscript(runtime).build(),
                mock(ReviewedRounds.class))
            .humanSaid(task);

    assertThat(said).isEmpty();
  }
}
