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

class OrphanScanTest {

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
  void findsLeftoverWorktreeAndCountsTheSecretsStillSittingInIt() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-40-demo"));
    Files.createDirectories(orphan.resolve("app"));
    Files.writeString(orphan.resolve("app").resolve(".env"), "TOKEN=secret");
    Files.writeString(orphan.resolve("app").resolve("key.pem"), "-----BEGIN KEY-----");
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "demo",
                        new ProjectConfig(repo.toString(), "origin/main", "dev", List.of())))
                .withWorktree(
                    ConfigFile.WorktreeConfig.defaults()
                        .withCopyGlobs(List.of("**/.env", "**/*.pem"))));

    var listed = orphans.scan();

    assertThat(listed)
        .singleElement()
        .satisfies(found -> {
          assertThat(found.path()).isEqualTo(orphan);
          assertThat(found.projectKey()).isEqualTo("demo");
          assertThat(found.secretFiles()).isEqualTo(2);
        });
  }

  @Test
  void leavesEveryRepositoryOfLiveTaskAloneNotJustItsFirst() throws IOException {
    Path agentRuns = Files.createDirectories(root.resolve("ABC-1-alpha"));
    Path alsoEdited = Files.createDirectories(root.resolve("ABC-1-demo"));
    state.putTask(
        "ABC-1",
        TaskState.builder(
                List.of(
                    TaskRepo.of("alpha", agentRuns.toString()),
                    TaskRepo.of("demo", alsoEdited.toString())),
                TaskStatus.IN_PROGRESS)
            .build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void countsSecretLeftAtTheRootOfAnOrphanTheSameWayItWasCopiedThere() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-42-demo"));
    Files.writeString(orphan.resolve(".env"), "TOKEN=secret");

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.secretFiles()).isEqualTo(1));
  }

  @Test
  void listsFolderUnderTheDataFolderNoTaskOwns() throws IOException {
    Path left = Files.createDirectories(root.resolve("tasks/ABC-43/worktrees/demo"));

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> {
          assertThat(found.path()).isEqualTo(left);
          assertThat(found.name()).isEqualTo("ABC-43/demo");
          assertThat(found.projectKey()).isEqualTo("demo");
        });
  }

  @Test
  void leavesFolderUnderTheDataFolderOfLiveTaskAlone() throws IOException {
    Path live = Files.createDirectories(root.resolve("tasks/ABC-44/worktrees/demo"));
    state.putTask(
        "ABC-44", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void listsWorktreeLeftInTheOldWorktreesFolderOfTheDataFolderThatNoTaskOwns() throws IOException {
    Path left = Files.createDirectories(root.resolve("worktrees/demo/ABC-50"));

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> {
          assertThat(found.path()).isEqualTo(left);
          assertThat(found.projectKey()).isEqualTo("demo");
        });
  }
}
