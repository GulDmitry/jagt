package dev.jagt.orchestrator.service.worktree.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.BoundedGit;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.CommitReads;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.GitRepos;
import dev.jagt.orchestrator.service.git.GitServicesModel;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeDiffsReviewKeyTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final ConfigService configService = mock(ConfigService.class);
  private final DiffReads diffReads =
      new DiffReads(
          GitServicesModel.commands(runner), new SharedKnowledgeFiles(), new BoundedGit(runner));
  private final WorktreeDiffs changes =
      new WorktreeDiffs(
          new WorktreeRepos(configService),
          diffReads,
          new ChangedFiles(
              GitServicesModel.commands(runner), new SharedKnowledgeFiles(), diffReads),
          new RoundDiffs(
              new WorktreeRepos(configService),
              diffReads,
              new CommitReads(GitServicesModel.commands(runner), diffReads)));

  @Test
  void keepsTheKeyWhenTheSessionCommitsTheChangeItHandedBackAndMovesItWhenTheChangeMoves()
      throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "1\n");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "work");
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig(repo.toString(), "main", "dev", List.of()));
    TaskState task =
        TaskStateBuilder.of("demo", repo.toString(), TaskStatus.REVIEW_PENDING).build();
    Files.writeString(repo.resolve("f.txt"), "1\n2\n");
    String handedBack = changes.reviewKey(task);

    GitRepos.git(runner, repo, "commit", "-qam", "ship");
    String shipped = changes.reviewKey(task);
    Files.writeString(repo.resolve("f.txt"), "1\n2\n3\n");
    String edited = changes.reviewKey(task);

    assertThat(shipped).isEqualTo(handedBack);
    assertThat(edited).isNotEqualTo(handedBack);
  }

  @Test
  void movesTheKeyWhenSameSizeChangeSitsInFileTheQuoteOmits() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "1\n");
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig(repo.toString(), "main", "dev", List.of()));
    TaskState task =
        TaskStateBuilder.of("demo", repo.toString(), TaskStatus.REVIEW_PENDING).build();
    String body = "a line of forty characters, give or take\n".repeat(4000);
    Files.writeString(repo.resolve("f.txt"), body + "last line A\n");
    String before = changes.reviewKey(task);

    Files.writeString(repo.resolve("f.txt"), body + "last line B\n");
    String after = changes.reviewKey(task);

    assertThat(after).isNotEqualTo(before);
  }
}
