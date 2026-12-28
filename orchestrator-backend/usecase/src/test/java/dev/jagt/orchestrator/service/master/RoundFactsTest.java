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
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoundFactsTest {

  private final TicketTexts tickets = mock(TicketTexts.class);
  private final ReviewedRounds reviewed = mock(ReviewedRounds.class);

  @Test
  void quotesWhatTheTaskWasOpenedWithWhereTicketWasAlsoRead(@TempDir Path worktree)
      throws Exception {
    Files.writeString(worktree.resolve("task_request.md"), "make the page size configurable");
    when(tickets.of("ABC-1")).thenReturn(Optional.of("Summary: accept v3 calls"));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    RoundFacts facts =
        new RoundFacts(tickets, mock(WorktreeDiffs.class), sessionRoles().build(), reviewed);

    assertThat(List.of(facts.request(task), facts.ticket("ABC-1").orElseThrow()))
        .containsExactly("make the page size configurable", "Summary: accept v3 calls");
  }

  @Test
  void quotesTheDiffOfTheRoundAsTheChangesReadIt(@TempDir Path worktree) {
    WorktreeDiffs changes = mock(WorktreeDiffs.class);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(reviewed.judgedHeads(task)).thenReturn(Map.of("proj", "abc123"));
    when(changes.diff(task, Map.of("proj", "abc123"))).thenReturn("+int x;\n");

    String diff = new RoundFacts(tickets, changes, sessionRoles().build(), reviewed).diff(task);

    assertThat(diff).isEqualTo("+int x;\n");
  }

  @Test
  void listsTheChangedPathsOfEveryRepositoryTogether(@TempDir Path worktree) {
    WorktreeDiffs changes = mock(WorktreeDiffs.class);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(changes.paths(task))
        .thenReturn(
            Optional.of(Map.of("api", List.of("A.java", "B.java"), "web", List.of("c.js"))));

    Optional<List<String>> paths =
        new RoundFacts(tickets, changes, sessionRoles().build(), reviewed).paths(task);

    assertThat(paths)
        .hasValueSatisfying(
            all -> assertThat(all).containsExactlyInAnyOrder("A.java", "B.java", "c.js"));
  }

  @Test
  void givesTheTasksOwnDiffAsTheChangesReadIt(@TempDir Path worktree) {
    WorktreeDiffs changes = mock(WorktreeDiffs.class);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(changes.ownDiff(task)).thenReturn(Optional.of("abc123"));

    Optional<String> own =
        new RoundFacts(tickets, changes, sessionRoles().build(), reviewed).ownDiff(task);

    assertThat(own).contains("abc123");
  }

  @Test
  void quotesTheNotesTheSessionLeftWithoutTheirPadding(@TempDir Path worktree) throws Exception {
    Files.writeString(
        worktree.resolve(Artifact.NOTES.fileName()), "\n disputed: the guard is right \n");
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    String notes =
        new RoundFacts(tickets, mock(WorktreeDiffs.class), sessionRoles().build(), reviewed)
            .notes(task);

    assertThat(notes).isEqualTo("disputed: the guard is right");
  }

  @Test
  void quotesThePlanTheSessionWroteWithoutItsPadding(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve(Artifact.PLAN.fileName()), "\n1. add the v3 route\n");
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();

    String plan =
        new RoundFacts(tickets, mock(WorktreeDiffs.class), sessionRoles().build(), reviewed)
            .plan(task);

    assertThat(plan).isEqualTo("1. add the v3 route");
  }

  @Test
  void quotesWhatTheHumanTypedAsTheAgentRecordHoldsIt(@TempDir Path worktree) {
    AgentTranscript runtime = mock(AgentTranscript.class);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(runtime.humanSaid(worktree, Set.of(AgentWindows.NUDGE)))
        .thenReturn(new Reading.Read<>(List.of("keep v2")));

    Optional<List<String>> said =
        new RoundFacts(
                tickets,
                mock(WorktreeDiffs.class),
                sessionRoles().withTranscript(runtime).build(),
                reviewed)
            .humanSaid(task);

    assertThat(said).contains(List.of("keep v2"));
  }

  @Test
  void quotesTheNotesOnlyUpToTheCharactersTheSessionIsAllowed(@TempDir Path worktree)
      throws Exception {
    Files.writeString(worktree.resolve(Artifact.NOTES.fileName()), "n".repeat(16_005));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    String notes =
        new RoundFacts(tickets, mock(WorktreeDiffs.class), sessionRoles().build(), reviewed)
            .notes(task);

    assertThat(notes).isEqualTo("n".repeat(16_000) + "\n… 5 more characters cut");
  }

  @Test
  void quotesThePlanByItsHeadWithTheCountOfCharactersCut(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve(Artifact.PLAN.fileName()), "p".repeat(40_003));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();

    String plan =
        new RoundFacts(tickets, mock(WorktreeDiffs.class), sessionRoles().build(), reviewed)
            .plan(task);

    assertThat(plan).isEqualTo("p".repeat(40_000) + "\n… 3 more characters cut");
  }

  @Test
  void quotesTheNotesWholeAtExactlyTheAllowedCharacters(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve(Artifact.NOTES.fileName()), "n".repeat(16_000));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    String notes =
        new RoundFacts(tickets, mock(WorktreeDiffs.class), sessionRoles().build(), reviewed)
            .notes(task);

    assertThat(notes).isEqualTo("n".repeat(16_000));
  }
}
