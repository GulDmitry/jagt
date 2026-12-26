package dev.jagt.orchestrator.startup.instance;

import static dev.jagt.orchestrator.startup.instance.TestShopConfigBuilder.shop;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepositoryLocksTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final Processes host = mock(Processes.class, _ -> new Reading.Gone<>());

  @Test
  void writesTheInstanceAndItsProcessIntoTheRepositorysLock(@TempDir Path repository)
      throws IOException {
    Files.createDirectory(repository.resolve(".git"));

    when(configService.load()).thenReturn(shop(repository).build());

    new RepositoryLocks(configService, Instance.of("t1"), host).take();

    assertThat(Files.readString(repository.resolve(".git/jagt-instance.lock")))
        .isEqualTo("t1 " + ProcessHandle.current().pid() + "\n");
  }

  @Test
  void keepsAnotherLiveInstancesLockAndNamesItsHolder(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    long other = ProcessHandle.current().parent().orElseThrow().pid();
    Path lock = repository.resolve(".git/jagt-instance.lock");
    Files.writeString(lock, "live " + other + "\n");
    doReturn(new Reading.Read<>(new Processes.Running(other))).when(host).process(other);
    when(configService.load()).thenReturn(shop(repository).build());
    RepositoryLocks locks = new RepositoryLocks(configService, Instance.of("t1"), host);

    locks.take();

    assertThat(Files.readString(lock)).isEqualTo("live " + other + "\n");
    assertThat(locks.problems())
        .extracting(Problem::key, Problem::text)
        .containsExactly(
            tuple(
                "orchestrator.projects",
                "A project's repository is held by instance 'live' (process "
                    + other
                    + ") through "
                    + lock
                    + ": stop that instance, or name another repository."));
  }

  @Test
  void takesOverTheLockOfProcessThatIsGone(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    Path lock = repository.resolve(".git/jagt-instance.lock");
    Files.writeString(lock, "live 999999999\n");
    when(configService.load()).thenReturn(shop(repository).build());
    RepositoryLocks locks = new RepositoryLocks(configService, Instance.of("t1"), host);

    assertThat(locks.problems()).isEmpty();
    locks.take();

    assertThat(Files.readString(lock)).isEqualTo("t1 " + ProcessHandle.current().pid() + "\n");
  }

  @Test
  void takesOverLockItCannotRead(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    Path lock = repository.resolve(".git/jagt-instance.lock");
    Files.writeString(lock, "garbage");
    when(configService.load()).thenReturn(shop(repository).build());
    RepositoryLocks locks = new RepositoryLocks(configService, Instance.of("t1"), host);

    assertThat(locks.problems()).isEmpty();
  }

  @Test
  void isNotHeldAgainstItsOwnProcess(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    when(configService.load()).thenReturn(shop(repository).build());
    RepositoryLocks locks = new RepositoryLocks(configService, Instance.of("t1"), host);
    locks.take();

    assertThat(locks.problems()).isEmpty();
  }

  @Test
  void releasesTheLockItHoldsAndNoOtherInstancesLock(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    when(configService.load()).thenReturn(shop(repository).build());
    RepositoryLocks ours = new RepositoryLocks(configService, Instance.of("t1"), host);
    ours.take();

    ours.release();

    assertThat(repository.resolve(".git/jagt-instance.lock")).doesNotExist();
  }

  @Test
  void leavesAnotherLiveInstancesLockOnRelease(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    Path lock = repository.resolve(".git/jagt-instance.lock");
    Files.writeString(lock, "live 1\n");
    doReturn(new Reading.Read<>(new Processes.Running(1L))).when(host).process(1L);
    when(configService.load()).thenReturn(shop(repository).build());

    new RepositoryLocks(configService, Instance.of("t1"), host).release();

    assertThat(lock).exists();
  }

  @Test
  void namesHeldRepositoryOnceWhenTwoProjectsShareIt(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    Files.writeString(repository.resolve(".git/jagt-instance.lock"), "live 1\n");
    doReturn(new Reading.Read<>(new Processes.Running(1L))).when(host).process(1L);
    ProjectConfig project = new ProjectConfig(repository.toString(), "main", null, List.of());
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults().withProjects(Map.of("shop", project, "shop-two", project)));

    assertThat(new RepositoryLocks(configService, Instance.of("t1"), host).problems()).hasSize(1);
  }

  @Test
  void locksNothingForProjectClonedFromAnUrl(@TempDir Path repository) throws IOException {
    Files.createDirectory(repository.resolve(".git"));
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        new ProjectConfig(
                            new ProjectConfig.Repository(
                                repository.toString(),
                                List.of(),
                                null,
                                List.of(),
                                List.of(),
                                "https://example.com/shop.git",
                                null,
                                null),
                            new ProjectConfig.Branches("main", null, null, Map.of()),
                            ProjectConfig.CodeHost.defaults(),
                            new ProjectConfig.Verify(List.of(), null, List.of()),
                            ProjectConfig.Setup.NONE))));

    new RepositoryLocks(configService, Instance.of("t1"), host).take();

    assertThat(repository.resolve(".git/jagt-instance.lock")).doesNotExist();
  }
}
