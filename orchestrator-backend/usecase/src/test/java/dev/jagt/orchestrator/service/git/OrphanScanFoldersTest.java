package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class OrphanScanFoldersTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {});

  @TempDir private Path root;
  private final ConfigService config = mock(ConfigService.class);
  private Path repo;
  private StateService state;
  private OrphanScan orphans;

  @BeforeEach
  void setUp() throws IOException {
    repo = Files.createDirectories(root.resolve("demo-repo"));
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    state = new StateService(new JsonMapper(), paths, REDUCER, _ -> {});
    orphans = new OrphanScan(config, state, paths);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "demo",
                        new ProjectConfig(repo.toString(), "origin/main", "dev", List.of())))
                .withWorktree(
                    ConfigFile.WorktreeConfig.defaults().withCopyGlobs(List.of("**/.env"))));
  }

  @Test
  void leavesWorktreeInTheOldWorktreesFolderThatLiveTaskRecordedAlone() throws IOException {
    Path live = Files.createDirectories(root.resolve("worktrees/demo/ABC-51"));
    Files.createDirectories(root.resolve("worktrees/demo/ABC-51-deploy"));
    state.putTask(
        "ABC-51", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void leavesTheWorktreeOfLiveTaskAlone() throws IOException {
    Path live = Files.createDirectories(root.resolve("ABC-41-demo"));
    state.putTask(
        "ABC-41", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void ignoresCheckoutSomebodyCutByHandOutsideJagt() throws IOException {
    Path byHand = Files.createDirectories(root.resolve("ABC-46-demo"));
    Files.createDirectories(repo.resolve(".git/worktrees/ABC-46-demo"));
    Files.writeString(
        byHand.resolve(".git"), "gitdir: " + repo.resolve(".git/worktrees/ABC-46-demo") + "\n");
    Files.writeString(byHand.resolve(".env"), "TOKEN=secret");

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void reportsCheckoutJagtCutItselfAndNobodyRetired() throws IOException {
    Path cutByJagt = Files.createDirectories(root.resolve("ABC-47-demo"));
    Files.createDirectories(repo.resolve(".git/worktrees/ABC-47-demo"));
    Files.writeString(
        cutByJagt.resolve(".git"), "gitdir: " + repo.resolve(".git/worktrees/ABC-47-demo") + "\n");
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
        TaskState.builder(List.of(TaskRepo.of("demo", null)), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.path()).isEqualTo(orphan));
  }
}
