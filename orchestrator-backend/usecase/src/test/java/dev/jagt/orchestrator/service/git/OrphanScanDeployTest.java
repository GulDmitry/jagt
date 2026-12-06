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
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class OrphanScanDeployTest {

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

  @ParameterizedTest
  @ValueSource(strings = {"-deploy", "-revert"})
  void leavesTheDeployAndRevertWorktreeUnderTheDataFolderOfLiveTaskAlone(String name)
      throws IOException {
    Path live = Files.createDirectories(root.resolve("tasks/ABC-44/worktrees/demo"));
    Files.createDirectories(root.resolve("tasks/ABC-44/worktrees").resolve("demo" + name));
    state.putTask(
        "ABC-44", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"-deploy", "-revert"})
  void listsTheDeployAndRevertWorktreeUnderTheDataFolderOfTaskThatIsGone(String name)
      throws IOException {
    Path left =
        Files.createDirectories(root.resolve("tasks/ABC-45/worktrees").resolve("demo" + name));

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.path()).isEqualTo(left));
  }

  @Test
  void recognisesBothTaskWorktreeAndAnAbandonedDeployWorktree() {
    List<String> onDisk =
        List.of(
            "ABC-40-demo",
            "ABC-41-demo",
            "ABC-41-deploy",
            "demo-repo",
            "something-else",
            "XYZ-1-other");

    Set<String> orphans =
        OrphanScan.orphanNames(onDisk, "demo", Set.of("ABC-41-demo", "ABC-41-deploy"), _ -> true);

    assertThat(orphans).containsExactly("ABC-40-demo");
  }

  @Test
  void treatsDeployLeftoverOfRetiredTaskAsAnOrphan() {
    Set<String> orphans =
        OrphanScan.orphanNames(List.of("ABC-40-deploy", "demo-repo"), "demo", Set.of(), _ -> true);

    assertThat(orphans).containsExactly("ABC-40-deploy");
  }

  @Test
  void treatsRevertLeftoverAsAnOrphanJustLikeDeployOne() {
    Set<String> orphans =
        OrphanScan.orphanNames(List.of("ABC-40-revert", "demo-repo"), "demo", Set.of(), _ -> true);

    assertThat(orphans).containsExactly("ABC-40-revert");
  }

  @Test
  void reportsDeployDirectoryHoldingNoCheckoutWhileItsTaskIsStillAlive() throws IOException {
    Path live = Files.createDirectories(root.resolve("ABC-41-demo"));
    Path residue = Files.createDirectories(root.resolve("ABC-41-deploy"));
    Files.createDirectories(residue.resolve(".idea"));
    state.putTask(
        "ABC-41", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.path()).isEqualTo(residue));
  }

  @Test
  void reportsDeployDirectoryWhoseCheckoutWasUnregisteredButNeverDeleted() throws IOException {
    final Path live = Files.createDirectories(root.resolve("ABC-41-demo"));
    Path unregistered = Files.createDirectories(root.resolve("ABC-41-deploy"));
    Files.writeString(
        unregistered.resolve(".git"),
        "gitdir: " + repo.resolve(".git/worktrees/ABC-41-deploy") + "\n");
    Files.writeString(unregistered.resolve(".env"), "TOKEN=secret");
    state.putTask(
        "ABC-41", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan())
        .singleElement()
        .satisfies(found -> assertThat(found.secretFiles()).isEqualTo(1));
  }

  @Test
  void leavesTheDeployDirectoryOfLiveTaskWhileItHoldsRealCheckout() throws IOException {
    Path live = Files.createDirectories(root.resolve("ABC-41-demo"));
    Files.createDirectories(root.resolve("ABC-41-deploy").resolve(".git"));
    state.putTask(
        "ABC-41", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }

  @Test
  void leavesTheDeployDirectoryOfLiveTaskWhoseCheckoutPointerCannotBeRead() throws IOException {
    Path live = Files.createDirectories(root.resolve("ABC-41-demo"));
    Path pointer =
        Files.writeString(
            Files.createDirectories(root.resolve("ABC-41-deploy")).resolve(".git"),
            "gitdir: " + repo.resolve(".git/worktrees/ABC-41-deploy") + "\n");
    Files.setPosixFilePermissions(pointer, PosixFilePermissions.fromString("---------"));
    state.putTask(
        "ABC-41", TaskState.builder("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

    assertThat(orphans.scan()).isEmpty();
  }
}
