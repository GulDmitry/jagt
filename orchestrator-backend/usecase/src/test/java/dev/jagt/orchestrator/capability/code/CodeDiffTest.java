package dev.jagt.orchestrator.capability.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.EditorDriver;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.DiffCheckouts;
import dev.jagt.orchestrator.service.worktree.DiffBases;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CodeDiffTest {

  private final EditorDriver editor = mock(EditorDriver.class);
  private final ConfigService config = mock(ConfigService.class);
  private final DiffCheckouts diffs = mock(DiffCheckouts.class);

  @BeforeEach
  void checkoutsOfBaseAndCleanWorktree() {
    when(diffs.checkoutBaseForDiff(any(), any(), any(), any())).thenReturn(Path.of("/tmp/base"));
    when(diffs.checkoutWorktreeCleanForDiff(any(), any(), any(), any(), any()))
        .thenReturn(Path.of("/tmp/clean"));
  }

  @Test
  void showsTheChangeAgainstTheBaseBranchWhenTheHumanAsksForDiff() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));

    String opened = new CodeDiff(new DiffBases(config), diffs, editor).open("ABC-1", task);

    verify(editor).openDiff(Path.of("/tmp/base"), Path.of("/tmp/clean"));
    assertThat(opened)
        .isEqualTo(
            "Opened STATIC diff of ABC-1 (changes vs origin/main)"
                + " — snapshot, does not refresh; re-run for a fresh one");
  }

  @Test
  void diffsAgainstWhatTheRequestTargetsRatherThanWhereDeployLands() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/repo", "origin/release/stage", "dev", List.of()));

    new CodeDiff(new DiffBases(config), diffs, editor).open("ABC-1", task);

    verify(diffs).checkoutBaseForDiff(Path.of("/repo"), "origin/release/stage", "ABC-1", "proj");
  }

  @Test
  void diffsEveryRepositoryAgainstItsOwnTargetWhenTheTaskSpansTwoProjects() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("web", "/web-wt")))
            .build();
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/api-repo", "origin/main", "dev", List.of()));
    when(config.project("web"))
        .thenReturn(new ProjectConfig("/web-repo", "origin/next", "dev", List.of()));

    String opened = new CodeDiff(new DiffBases(config), diffs, editor).open("ABC-1", task);

    assertThat(opened).contains("(api vs origin/main, web vs origin/next)");
    verify(diffs).checkoutBaseForDiff(Path.of("/api-repo"), "origin/main", "ABC-1", "api");
    verify(diffs).checkoutBaseForDiff(Path.of("/web-repo"), "origin/next", "ABC-1", "web");
  }

  @Test
  void opensNoDiffForTaskThatHasNoRepositoryYet() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
            .repos(List.of(TaskRepo.of(null, "/scratch/ABC-1")))
            .build();

    String answer = new CodeDiff(new DiffBases(config), diffs, editor).open("ABC-1", task);

    assertThat(answer)
        .isEqualTo("Nothing to diff yet: ABC-1 has no repository until its plan is approved");
    verifyNoInteractions(editor);
  }
}
