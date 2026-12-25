package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PlanScopeTest {

  private final RoundFacts facts = mock(RoundFacts.class);
  private final AgentFiles agentFiles = mock(AgentFiles.class);
  private final TaskState task =
      TaskStateBuilder.of("proj", "/w/proj", TaskStatus.REVIEW_PENDING).build();
  private final PlanScope scope = new PlanScope(facts, agentFiles);

  @Test
  @Tag("scenario:review/a-changed-file-the-plan-does-not-list")
  void quotesEachChangedFileThePlanDoesNotList() {
    when(facts.paths(task))
        .thenReturn(Optional.of(List.of("src/Status.java", "src/Other.java", "docs/b.md")));
    when(facts.plan(task)).thenReturn("## Files\n- src/Status.java\n");
    when(facts.notes(task)).thenReturn("");

    assertThat(scope.of(task))
        .contains("<plan_scope>\n- src/Other.java\n- docs/b.md\n</plan_scope>")
        .doesNotContain("src/Status.java");
  }

  @Test
  @Tag("scenario:review/a-changed-file-the-plan-does-not-list")
  void quotesNothingWhereThePlanListsEveryChangedFile() {
    when(facts.paths(task)).thenReturn(Optional.of(List.of("src/Status.java", "docs/a.md")));
    when(facts.plan(task)).thenReturn("## Files\n- src/Status.java\n- docs/\n");
    when(facts.notes(task)).thenReturn("");

    assertThat(scope.of(task)).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-plan-that-lists-no-files")
  void saysThePlanListsNoFilesWhereItHasNoFilesSection() {
    when(facts.paths(task)).thenReturn(Optional.of(List.of("src/Status.java")));
    when(facts.plan(task)).thenReturn("## Acceptance criteria\n- [here] shows the status\n");

    assertThat(scope.of(task)).isEqualTo("<plan_scope>\nplan lists no files\n</plan_scope>\n");
  }

  @Test
  @Tag("scenario:review/a-file-the-notes-own-up-to")
  void leavesOutTheFileNamedBySideChangeLine() {
    when(facts.paths(task)).thenReturn(Optional.of(List.of("src/Status.java", "src/Price.java")));
    when(facts.plan(task)).thenReturn("## Files\n- src/Status.java\n");
    when(facts.notes(task)).thenReturn("side-change: src/Price.java — first() no longer throws");

    assertThat(scope.of(task)).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-file-the-notes-own-up-to")
  void leavesOutTheAgentFileWhereAnAgentFileLineIsWritten() {
    when(facts.paths(task)).thenReturn(Optional.of(List.of("src/Status.java", "AGENTS.md")));
    when(facts.plan(task)).thenReturn("## Files\n- src/Status.java\n");
    when(facts.notes(task)).thenReturn("agent-file: the build needs JAVA_HOME");
    when(agentFiles.projectAgentFiles()).thenReturn(List.of("AGENTS.md"));

    assertThat(scope.of(task)).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-file-the-notes-own-up-to")
  void quotesAnAgentFileWhereNoAgentFileLineIsWritten() {
    when(facts.paths(task)).thenReturn(Optional.of(List.of("src/Status.java", "AGENTS.md")));
    when(facts.plan(task)).thenReturn("## Files\n- src/Status.java\n");
    when(facts.notes(task)).thenReturn("side-change: src/Status.java — a note");
    when(agentFiles.projectAgentFiles()).thenReturn(List.of("AGENTS.md"));

    assertThat(scope.of(task)).contains("- AGENTS.md");
  }

  @Test
  @Tag("scenario:review/a-changed-file-the-plan-does-not-list")
  void quotesNothingWhereGitCouldNotNameTheChangedFiles() {
    when(facts.paths(task)).thenReturn(Optional.empty());

    assertThat(scope.of(task)).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-changed-file-the-plan-does-not-list")
  void quotesThirtyFilesAndCountsTheRest() {
    when(facts.paths(task))
        .thenReturn(
            Optional.of(IntStream.range(0, 33).mapToObj(n -> "src/F" + n + ".java").toList()));
    when(facts.plan(task)).thenReturn("## Files\n- docs/a.md\n");
    when(facts.notes(task)).thenReturn("");

    assertThat(scope.of(task)).contains("- src/F29.java\nand 3 more\n").doesNotContain("F30");
  }

  @Test
  @Tag("scenario:review/a-changed-file-the-plan-does-not-list")
  void countsNoRestWhereExactlyThirtyFilesAreUnlisted() {
    when(facts.paths(task))
        .thenReturn(
            Optional.of(IntStream.range(0, 30).mapToObj(n -> "src/F" + n + ".java").toList()));
    when(facts.plan(task)).thenReturn("## Files\n- docs/a.md\n");
    when(facts.notes(task)).thenReturn("");

    assertThat(scope.of(task)).contains("- src/F29.java\n</plan_scope>").doesNotContain("more");
  }
}
