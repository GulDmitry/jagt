package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrphanScanFoldersTest {

  @TempDir private Path root;
  private StateService state;
  private OrphanScan orphans;

  @BeforeEach
  void setUp() throws IOException {
    ConfigService config = mock(ConfigService.class);
    TestOrphanScanBuilder demo = new TestOrphanScanBuilder(root);
    state = demo.state();
    orphans = new OrphanScan(config, state, demo.paths());
    when(config.load()).thenReturn(demo.projects());
  }

  @Test
  void leavesWorktreeInTheOldWorktreesFolderThatLiveTaskRecordedAlone() throws IOException {
    Path live = Files.createDirectories(root.resolve("worktrees/demo/ABC-51"));
    Files.createDirectories(root.resolve("worktrees/demo/ABC-51-deploy"));
    state.putTask(
        "ABC-51", TaskStateBuilder.of("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void leavesTheWorktreeOfLiveTaskAlone() throws IOException {
    Path live = Files.createDirectories(root.resolve("ABC-41-demo"));
    state.putTask(
        "ABC-41", TaskStateBuilder.of("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void ignoresCheckoutSomebodyCutByHandOutsideJagt() throws IOException {
    Path byHand = Files.createDirectories(root.resolve("ABC-46-demo"));
    Files.createDirectories(root.resolve("demo-repo").resolve(".git/worktrees/ABC-46-demo"));
    Files.writeString(
        byHand.resolve(".git"),
        "gitdir: " + root.resolve("demo-repo").resolve(".git/worktrees/ABC-46-demo") + "\n");
    Files.writeString(byHand.resolve(".env"), "TOKEN=secret");

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void reportsCheckoutJagtCutItselfAndNobodyRetired() throws IOException {
    Path cutByJagt = Files.createDirectories(root.resolve("ABC-47-demo"));
    Files.createDirectories(root.resolve("demo-repo").resolve(".git/worktrees/ABC-47-demo"));
    Files.writeString(
        cutByJagt.resolve(".git"),
        "gitdir: " + root.resolve("demo-repo").resolve(".git/worktrees/ABC-47-demo") + "\n");
    Files.writeString(cutByJagt.resolve("task_context.md"), "the task");

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.path()).isEqualTo(cutByJagt));
  }

  @Test
  void stillFindsLeftoverWhenLiveTaskHasNotCutWorktreeInOneOfItsRepositories() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-40-demo"));
    state.putTask(
        "ABC-41",
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("demo", null)))
            .build());

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.path()).isEqualTo(orphan));
  }
}
