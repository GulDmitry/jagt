package dev.jagt.orchestrator.service.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TaskArtifactsTest {

  @TempDir private Path worktree;

  private final StateService state = mock(StateService.class);
  private final TaskArtifacts artifacts = new TaskArtifacts(state);

  @BeforeEach
  void taskWithWorktree() {
    when(state.canonicalTaskId("ABC-42")).thenReturn("ABC-42");
    when(state.task("ABC-42"))
        .thenReturn(
            Optional.of(
                TaskStateBuilder.of("web", worktree.toString(), TaskStatus.IN_PROGRESS).build()));
  }

  @Nested
  class DocumentListing {
    @Test
    void listsOnlyTheDocumentsThatExistInTheWorktree() throws Exception {
      Files.writeString(worktree.resolve("plan.md"), "# plan");
      Files.writeString(worktree.resolve("task_visual.md"), "sketch");
      Files.writeString(worktree.resolve("README.md"), "not a document of a task");

      assertThat(artifacts.present("ABC-42")).containsExactly("plan.md", "task_visual.md");
    }

    @Test
    void listsThePlanAndTheSketchFirstAndTheReviewersNotesLast() throws Exception {
      Files.writeString(worktree.resolve("master-review.md"), "verdict");
      Files.writeString(worktree.resolve("master-decisions.md"), "decided");
      Files.writeString(worktree.resolve("task_request.md"), "asked");
      Files.writeString(worktree.resolve("task_visual.md"), "sketch");
      Files.writeString(worktree.resolve("plan.md"), "# plan");

      assertThat(artifacts.present("ABC-42"))
          .containsExactly(
              "plan.md",
              "task_visual.md",
              "task_request.md",
              "master-decisions.md",
              "master-review.md");
    }

    @Test
    void listsNothingForWorktreeHoldingNoDocument() {

      assertThat(artifacts.present("ABC-42")).isEmpty();
    }

    @Test
    void listsNothingForTaskWhoseWorktreeIsNotCutYet() {
      when(state.canonicalTaskId("ABC-43")).thenReturn("ABC-43");
      when(state.task("ABC-43"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of("web", worktree.resolve("not-cut").toString(), TaskStatus.NEW)
                      .build()));

      assertThat(artifacts.present("ABC-43")).isEmpty();
    }
  }

  @Nested
  @Tag("scenario:board-workspace/documents-named-by-a-pattern")
  class PatternNamedDocuments {
    @Test
    void listsTheReportAfterTheReviewAndThePartContextInItsPlace() throws Exception {
      Files.writeString(worktree.resolve("plan.md"), "# plan");
      Files.writeString(worktree.resolve("master-review.md"), "verdict");
      Files.writeString(worktree.resolve("acceptance-report.md"), "passed");
      Files.writeString(worktree.resolve("task_context-web.md"), "part");
      Files.writeString(worktree.resolve("task_context-api.md"), "part");
      Files.writeString(worktree.resolve("notes.md"), "not a document of a task");

      assertThat(artifacts.present("ABC-42"))
          .containsExactly(
              "plan.md",
              "task_context-api.md",
              "task_context-web.md",
              "master-review.md",
              "acceptance-report.md");
    }

    @Test
    void listsTheEvidenceReportOfItsFolderAlone() throws Exception {
      Files.createDirectory(worktree.resolve("acceptance"));
      Files.writeString(worktree.resolve("acceptance/report.json"), "{}");
      Files.writeString(worktree.resolve("acceptance/shot.png"), "x");

      assertThat(artifacts.present("ABC-42")).containsExactly("acceptance/report.json");
    }

    @Test
    void opensTheReportTheTabListed() throws Exception {
      Files.writeString(worktree.resolve("acceptance-report.md"), "passed");

      assertThat(artifacts.read("ABC-42", "acceptance-report.md")).isEqualTo("passed");
    }

    @Test
    void listsNoFolderNamedLikeReport() throws Exception {
      Files.createDirectory(worktree.resolve("x-report.md"));

      assertThat(artifacts.present("ABC-42")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"-report.md", "task_context-.md", "/x-report.md", "\\x-report.md"})
    void refusesNameThatLeavesTheWildcardNothingOrReachesOutside(String name) {

      assertThatThrownBy(() -> artifacts.read("ABC-42", name))
          .isInstanceOf(TaskArtifacts.UnknownArtifact.class);
    }

    @Test
    void refusesNameWithPathSeparatorThatEndsLikeReport() throws Exception {
      Files.createDirectory(worktree.resolve("sub"));
      Files.writeString(worktree.resolve("sub/x-report.md"), "nested");

      assertThatThrownBy(() -> artifacts.read("ABC-42", "sub/x-report.md"))
          .isInstanceOf(TaskArtifacts.UnknownArtifact.class);
    }
  }

  @Nested
  class DocumentReading {
    @Test
    void readsTheDocumentAsItStandsOnDiskNow() throws Exception {
      Files.writeString(worktree.resolve("plan.md"), "first");
      artifacts.read("ABC-42", "plan.md");
      Files.writeString(worktree.resolve("plan.md"), "second");

      assertThat(artifacts.read("ABC-42", "plan.md")).isEqualTo("second");
    }

    @Test
    void saysKnownDocumentIsAbsentWhenTheWorktreeHoldsNoSuchFile() {

      assertThatThrownBy(() -> artifacts.read("ABC-42", "plan.md"))
          .isInstanceOf(TaskArtifacts.ArtifactAbsent.class);
    }

    @Test
    void saysDocumentIsUnreadableRatherThanAbsentWhenItCannotBeRead() throws Exception {
      Files.write(worktree.resolve("plan.md"), new byte[(int) TaskArtifacts.MAX_BYTES + 1]);

      assertThatThrownBy(() -> artifacts.read("ABC-42", "plan.md"))
          .isInstanceOf(TaskArtifacts.ArtifactUnreadable.class);
    }

    @Test
    void readsDocumentOfExactlyTheSizeCeiling() throws Exception {
      Files.write(worktree.resolve("plan.md"), new byte[(int) TaskArtifacts.MAX_BYTES]);

      assertThat(artifacts.read("ABC-42", "plan.md")).hasSize((int) TaskArtifacts.MAX_BYTES);
    }
  }

  @Nested
  class DocumentRefusals {
    @Test
    void refusesNameOutsideTheDocumentsOfTaskWithoutTouchingTheDisk() throws Exception {
      Files.writeString(worktree.resolve("secret.txt"), "x");

      assertThatThrownBy(() -> artifacts.read("ABC-42", "../secret.txt"))
          .isInstanceOf(TaskArtifacts.UnknownArtifact.class);
      assertThatThrownBy(() -> artifacts.read("ABC-42", "secret.txt"))
          .isInstanceOf(TaskArtifacts.UnknownArtifact.class);
    }

    @Test
    void refusesTaskThatIsGone() {
      when(state.canonicalTaskId("ABC-9")).thenReturn("ABC-9");
      when(state.task("ABC-9")).thenReturn(Optional.empty());

      assertThatThrownBy(() -> artifacts.present("ABC-9")).isInstanceOf(Refusal.class);
      assertThatThrownBy(() -> artifacts.read("ABC-9", "plan.md")).isInstanceOf(Refusal.class);
    }

    @Test
    void refusesTaskWhoseWorktreePathIsBlankRatherThanReadingTheWorkingDirectory() {
      when(state.canonicalTaskId("ABC-42")).thenReturn("ABC-42");
      when(state.task("ABC-42"))
          .thenReturn(Optional.of(TaskStateBuilder.of("web", "", TaskStatus.IN_PROGRESS).build()));

      assertThatThrownBy(() -> artifacts.present("ABC-42")).isInstanceOf(Refusal.class);
    }
  }
}
