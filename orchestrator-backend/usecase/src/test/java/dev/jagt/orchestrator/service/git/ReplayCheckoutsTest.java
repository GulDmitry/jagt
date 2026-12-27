package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

class ReplayCheckoutsTest {

  private static final Path REPOSITORY = Path.of("/repo");

  @TempDir private Path checkout;

  private final GitCommands git = mock(GitCommands.class);
  private final WorktreeRemoval removal = mock(WorktreeRemoval.class);
  private final Processes processes = mock(Processes.class);
  private final ProjectConfig project = mock(ProjectConfig.class);
  private ReplayCheckouts checkouts;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void runsLockedActionsInline() {
    when(project.path()).thenReturn("/repo");
    when(project.baseBranchName()).thenReturn("main");
    when(git.locked(eq(REPOSITORY), any(Supplier.class)))
        .thenAnswer(call -> ((Supplier<Object>) call.getArgument(1)).get());
    doAnswer(
            call -> {
              ((Runnable) call.getArgument(1)).run();
              return null;
            })
        .when(git)
        .locked(eq(REPOSITORY), any(Runnable.class));
    checkouts = new ReplayCheckouts(git, removal, processes);
  }

  @Test
  void findsTheCommitTheBaseBranchAndTheCommitLastSharedAfterFetching() {
    when(git.remote(REPOSITORY)).thenReturn(Remote.ORIGIN);
    when(git.fetchPruning(Remote.ORIGIN, REPOSITORY)).thenReturn(new Processes.Result(0, "", ""));
    when(git.run(REPOSITORY, List.of("git", "merge-base", "origin/main", "c1")))
        .thenReturn(new Processes.Result(0, " abc123\n", ""));

    String base = checkouts.baseOf(project, "c1");

    assertThat(base).isEqualTo("abc123");
    verify(git).fetchPruning(Remote.ORIGIN, REPOSITORY);
  }

  @Test
  void cutsTheDiffAtTheCharacterLimit() {
    when(git.run(REPOSITORY, List.of("git", "diff", "b1..c1")))
        .thenReturn(new Processes.Result(0, "abcdef", ""));

    assertThat(checkouts.diff(project, "b1", "c1", 3)).isEqualTo("abc");
  }

  @Test
  void keepsTheWholeDiffWhereItIsExactlyAtTheLimit() {
    when(git.run(REPOSITORY, List.of("git", "diff", "b1..c1")))
        .thenReturn(new Processes.Result(0, "abcdef", ""));

    assertThat(checkouts.diff(project, "b1", "c1", 6)).isEqualTo("abcdef");
  }

  @Test
  void runsTheCommandInCheckoutWithTheGivenFilesThenRemovesIt() throws Exception {
    Processes.Result ran = new Processes.Result(0, "green", "");
    when(git.run(any(), any())).thenReturn(new Processes.Result(0, "", ""));
    when(processes.run(checkout, Duration.ofSeconds(5), List.of("make", "test"))).thenReturn(ran);

    Processes.Result result =
        checkouts.run(
            project,
            "c1",
            Map.of("note.txt", "given"),
            checkout,
            Duration.ofSeconds(5),
            List.of("make", "test"));

    assertThat(result).isEqualTo(ran);
    assertThat(Files.readString(checkout.resolve("note.txt"))).isEqualTo("given");
    InOrder order = inOrder(removal, git);
    order.verify(removal).clearWorktreePath(REPOSITORY, checkout);
    order
        .verify(git)
        .run(REPOSITORY, List.of("git", "worktree", "add", "--detach", checkout.toString(), "c1"));
    order.verify(removal).removeWorktree(REPOSITORY, checkout);
  }

  @Test
  void removesTheCheckoutWhereTheCommandFails() {
    when(git.run(any(), any())).thenReturn(new Processes.Result(0, "", ""));
    when(processes.run(any(), any(), any())).thenThrow(new IllegalStateException("boom"));

    assertThatThrownBy(() ->
            checkouts.run(
                project, "c1", Map.of(), checkout, Duration.ofSeconds(5), List.of("make")))
        .isInstanceOf(IllegalStateException.class);

    verify(removal).removeWorktree(REPOSITORY, checkout);
  }
}
