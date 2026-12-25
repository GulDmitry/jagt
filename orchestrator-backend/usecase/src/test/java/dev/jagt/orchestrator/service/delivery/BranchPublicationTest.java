package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BranchPublicationTest {

  private final GitCommands git = mock(GitCommands.class);
  private final RepositoryReads reads = mock(RepositoryReads.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final BranchPublication publication =
      new BranchPublication(git, reads, changes, configService);
  private final TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build();
  private final Path worktree = Path.of("/wt");
  private final List<String> push =
      List.of("git", "push", "origin", "refs/heads/ABC-42:refs/heads/ABC-42");
  private final List<String> tip = List.of("git", "rev-parse", "refs/heads/ABC-42");
  private final List<String> recordTip =
      List.of("git", "update-ref", "refs/jagt/pushed/ABC-42", "feed01");
  private final List<String> lastPushed =
      List.of("git", "rev-parse", "--verify", "--quiet", "refs/jagt/pushed/ABC-42");
  private final List<String> leasedPush =
      List.of(
          "git",
          "push",
          "--force-with-lease=refs/heads/ABC-42:beef02",
          "origin",
          "refs/heads/ABC-42:refs/heads/ABC-42");

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void carriesWithoutReadingGitWhereOneRequestIsOpen() {
    var repo = new TaskRepo("proj", "/wt", null, "https://host/r/1");

    assertThat(publication.carries(task, repo)).isTrue();

    verify(changes, never()).snapshot(anyString(), anyString(), anyString());
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void carriesWhereTheMergedRequestIsFollowedByNewWork() {
    var repo = new TaskRepo("proj", "/wt", null, "https://host/r/1").withMerged(true);
    when(configService.project("proj")).thenReturn(projectConfig().build());
    when(changes.snapshot(anyString(), anyString(), anyString()))
        .thenReturn(repoChange("proj").withAheadOfTarget(true).build());

    assertThat(publication.carries(task, repo)).isTrue();
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void doesNotCarryWhereNoRequestExistsAndTheWorktreeHoldsNothing() {
    when(configService.project("proj")).thenReturn(projectConfig().build());
    when(changes.snapshot(anyString(), anyString(), anyString()))
        .thenReturn(repoChange("proj").build());

    assertThat(publication.carries(task, TaskRepo.of("proj", "/wt"))).isFalse();
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void refusesToCarryWhereGitCannotReadTheRepository() {
    when(configService.project("proj")).thenReturn(projectConfig().build());
    when(changes.snapshot(anyString(), anyString(), anyString()))
        .thenReturn(repoChange("proj").unreadable());

    assertThatThrownBy(() -> publication.carries(task, TaskRepo.of("proj", "/wt")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("proj");
  }

  @Test
  void subjectIsTheLastCommitsFirstLineWithoutItsNewline() {
    when(git.run(worktree, List.of("git", "log", "-1", "--format=%s")))
        .thenReturn(new Processes.Result(0, "Fix the login\n", ""));

    assertThat(publication.subject("/wt")).isEqualTo("Fix the login");
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void pushesPlainAndKeepsThePushedTipWhereNothingIsRefused() {
    when(git.remote(worktree)).thenReturn(Remote.ORIGIN);
    when(git.run(worktree, tip)).thenReturn(new Processes.Result(0, "feed01\n", ""));
    when(git.run(worktree, push)).thenReturn(new Processes.Result(0, "", ""));
    when(git.run(worktree, recordTip)).thenReturn(new Processes.Result(0, "", ""));
    when(configService.project("proj")).thenReturn(projectConfig().withPath("/repo").build());
    when(reads.remoteUrl(Path.of("/repo"))).thenReturn("https://host/acme/app.git");

    var url = publication.publish("proj", "/wt", "ABC-42");

    assertThat(url).isEqualTo("https://host/acme/app.git");
    verify(git).run(worktree, recordTip);
    verify(git, never()).run(worktree, lastPushed);
  }

  @Test
  @Tag("scenario:git/a-lease-names-the-tip-jagt-pushed")
  void repeatsTheNonFastForwardPushUnderLeaseOnTheTipJagtPushedLast() {
    when(git.remote(worktree)).thenReturn(Remote.ORIGIN);
    when(git.run(worktree, tip)).thenReturn(new Processes.Result(0, "feed01\n", ""));
    when(git.run(worktree, push))
        .thenReturn(new Processes.Result(1, "", "! [rejected] ABC-42 (non-fast-forward)"));
    when(git.run(worktree, lastPushed)).thenReturn(new Processes.Result(0, "beef02\n", ""));
    when(git.run(worktree, leasedPush)).thenReturn(new Processes.Result(0, "", ""));
    when(git.run(worktree, recordTip)).thenReturn(new Processes.Result(0, "", ""));
    when(configService.project("proj")).thenReturn(projectConfig().withPath("/repo").build());
    when(reads.remoteUrl(Path.of("/repo"))).thenReturn("https://host/acme/app.git");

    var url = publication.publish("proj", "/wt", "ABC-42");

    assertThat(url).isEqualTo("https://host/acme/app.git");
    verify(git).run(worktree, recordTip);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "fatal: no permission",
        "! [remote rejected] ABC-42 -> ABC-42 (protected branch hook declined)",
        "! [rejected] ABC-42 -> ABC-42 (fetch first)"
      })
  @Tag("scenario:git/a-lease-names-the-tip-jagt-pushed")
  void refusesNamingTheCauseWithoutLeaseWhereTheRefusalIsNotNonFastForward(String stderr) {
    when(git.remote(worktree)).thenReturn(Remote.ORIGIN);
    when(git.run(worktree, tip)).thenReturn(new Processes.Result(0, "feed01\n", ""));
    when(git.run(worktree, push)).thenReturn(new Processes.Result(1, "", stderr + "\n"));

    assertThatThrownBy(() -> publication.publish("proj", "/wt", "ABC-42"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("ABC-42")
        .hasMessageContaining(stderr);
    verify(git, never()).run(worktree, lastPushed);
    verify(git, never()).run(worktree, leasedPush);
  }

  @Test
  @Tag("scenario:git/a-lease-names-the-tip-jagt-pushed")
  void refusesWithoutLeaseWhereJagtPushedNothingBefore() {
    when(git.remote(worktree)).thenReturn(Remote.ORIGIN);
    when(git.run(worktree, tip)).thenReturn(new Processes.Result(0, "feed01\n", ""));
    when(git.run(worktree, push))
        .thenReturn(new Processes.Result(1, "", "! [rejected] ABC-42 (non-fast-forward)"));
    when(git.run(worktree, lastPushed)).thenReturn(new Processes.Result(1, "", ""));

    assertThatThrownBy(() -> publication.publish("proj", "/wt", "ABC-42"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("non-fast-forward");
    verify(git, never()).run(worktree, leasedPush);
  }

  @Test
  @Tag("scenario:git/a-lease-names-the-tip-jagt-pushed")
  void refusesNamingTheCauseWhereEvenTheLeasedPushIsRefused() {
    when(git.remote(worktree)).thenReturn(Remote.ORIGIN);
    when(git.run(worktree, tip)).thenReturn(new Processes.Result(0, "feed01\n", ""));
    when(git.run(worktree, push))
        .thenReturn(new Processes.Result(1, "", "! [rejected] ABC-42 (non-fast-forward)"));
    when(git.run(worktree, lastPushed)).thenReturn(new Processes.Result(0, "beef02\n", ""));
    when(git.run(worktree, leasedPush)).thenReturn(new Processes.Result(1, "", "stale info\n"));

    assertThatThrownBy(() -> publication.publish("proj", "/wt", "ABC-42"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("stale info");
    verify(git, never()).run(worktree, recordTip);
  }
}
