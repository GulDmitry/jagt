package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.config.session.WorktreeConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrphanScanTest {

  @TempDir private Path root;
  private final ConfigService config = mock(ConfigService.class);
  private StateService state;
  private OrphanScan orphans;

  @BeforeEach
  void setUp() throws IOException {
    TestOrphanScanBuilder demo = new TestOrphanScanBuilder(root);
    state = demo.state();
    orphans = new OrphanScan(config, state, demo.paths());
    when(config.load()).thenReturn(demo.config());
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
                        new ProjectConfig(
                            root.resolve("demo-repo").toString(), "origin/main", "dev", List.of())))
                .withSessions(
                    new SessionsConfig(
                        null,
                        new WorktreeConfig(List.of("**/.env", "**/*.pem")),
                        null,
                        null,
                        null,
                        null,
                        null)));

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
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(
                List.of(
                    TaskRepo.of("alpha", agentRuns.toString()),
                    TaskRepo.of("demo", alsoEdited.toString())))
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
        "ABC-44", TaskStateBuilder.of("demo", live.toString(), TaskStatus.IN_PROGRESS).build());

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
