package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CarriedBlockTest {

  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final AgentTranscript runtime = mock(AgentTranscript.class);
  private final CarriedBlock block =
      new CarriedBlock(changes, sessionRoles().withTranscript(runtime).build());

  private static final String ROUND = "ROUND: answer note 105840";

  @Test
  void carriesWhatTheBoardKnowsGitsHistoryAndTheConversationsEndBeneathTheInstructions() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-42", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.message("two tests left"))
            .ticket(tb -> tb.title("Add export"))
            .build();
    when(changes.history(task, 40)).thenReturn("# proj\ncommits:\nabc123 Add export\n");
    when(runtime.conversationTail(Path.of("/wt/ABC-42"), 16_000, Set.of(AgentWindows.NUDGE)))
        .thenReturn(Optional.of("human: go on"));
    when(runtime.sessionLogOf(Path.of("/wt/ABC-42")))
        .thenReturn(Optional.of(Path.of("/logs/old.jsonl")));

    String carried = block.after("now handle empty files", task);

    assertThat(carried)
        .isEqualTo(
            """
            now handle empty files

            ## Carried from the previous session

            ### Where it stood
            — Add export. On the board: IN_PROGRESS; your last report: two tests left

            ### Git
            # proj
            commits:
            abc123 Add export

            ### Its last words, newest last
            human: go on

            ### Whole transcript, to grep as a last resort
            /logs/old.jsonl
            """);
  }

  @Test
  void carriesTheReportAndHistoryButNoConversationWhereTheOldSessionKeptNoTranscript() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-42", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.message("two tests left"))
            .ticket(tb -> tb.title("Add export"))
            .build();
    when(changes.history(task, 40)).thenReturn("# proj\ncommits:\nabc123 Add export\n");
    when(runtime.sessionLogOf(Path.of("/wt/ABC-42"))).thenReturn(Optional.empty());
    when(runtime.conversationTail(Path.of("/wt/ABC-42"), 16_000, Set.of(AgentWindows.NUDGE)))
        .thenReturn(Optional.empty());

    String carried = block.after("the round", task);

    assertThat(carried)
        .isEqualTo(
            """
            the round

            ## Carried from the previous session

            ### Where it stood
            — Add export. On the board: IN_PROGRESS; your last report: two tests left

            ### Git
            # proj
            commits:
            abc123 Add export

            """);
  }

  @Test
  void replacesTheBlockTheInstructionsAlreadyEndWithInsteadOfDoublingIt() {
    TaskState task = TaskStateBuilder.of("proj", "/wt/ABC-42", TaskStatus.IN_PROGRESS).build();
    when(runtime.sessionLogOf(Path.of("/wt/ABC-42")))
        .thenReturn(Optional.of(Path.of("/logs/new.jsonl")));
    String held =
        """
        the round

        ## Carried from the previous session

        ### Whole transcript
        /logs/old.jsonl
        """;

    String carried = block.after(held, task);

    assertThat(carried).contains("/logs/new.jsonl").doesNotContain("/logs/old.jsonl");
  }

  @ParameterizedTest
  @ValueSource(strings = {"an older instruction", "an older instruction\n\n" + ROUND})
  void putsTheUntakenRoundLastOfAllWhetherTheInstructionsAlreadyCarriedIt(String instructions) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-42", TaskStatus.REVIEW_PENDING)
            .round(rb ->
                rb.untaken(
                    new dev.jagt.orchestrator.task.review.Untaken(
                        "a1b2c3d4e5f60718", java.util.List.of(), ROUND)))
            .build();
    when(changes.history(task, 40)).thenReturn("");
    when(runtime.sessionLogOf(Path.of("/wt/ABC-42"))).thenReturn(Optional.empty());
    when(runtime.conversationTail(Path.of("/wt/ABC-42"), 16_000, Set.of(AgentWindows.NUDGE)))
        .thenReturn(Optional.empty());

    String carried = block.after(instructions, task);

    assertThat(carried)
        .startsWith("an older instruction")
        .contains("## Carried from the previous session")
        .endsWith(UntakenRound.HEADING + ROUND)
        .containsOnlyOnce(ROUND);
  }
}
