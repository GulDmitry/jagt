package dev.jagt.orchestrator.job.housekeeping;

import static dev.jagt.orchestrator.job.housekeeping.TestClonedProjectBuilder.clonedProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectClonesJobTest {

  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  @TempDir private Path dir;

  private final ProcessRunner runner = new ProcessRunner();
  private final ConfigService config = mock(ConfigService.class);
  private final ReachLedger reach = new ReachLedger();
  private final FakeJobFaults faults = new FakeJobFaults();
  private final ProjectClonesJob job =
      new ProjectClonesJob(config, new ProjectCloner(runner), reach, faults);
  private Path origin;

  @BeforeEach
  void anOriginHoldingOneCommit() throws Exception {
    origin = dir.resolve("origin.git");
    Path work = dir.resolve("work");
    runner.run(
        dir, TIMEOUT, List.of("git", "init", "-q", "--bare", "-b", "main", origin.toString()));
    runner.run(dir, TIMEOUT, List.of("git", "clone", "-q", origin.toString(), work.toString()));
    Files.writeString(work.resolve("f.txt"), "base");
    runner.run(work, TIMEOUT, List.of("git", "add", "."));
    runner.run(
        work,
        TIMEOUT,
        List.of("git", "-c", "user.email=t@t", "-c", "user.name=t", "commit", "-qm", "init"));
    runner.run(work, TIMEOUT, List.of("git", "push", "-q", "origin", "main"));
  }

  @Test
  void clonesTheUrlIntoTheFolderTheProjectIsPlacedAtWhereNothingStandsThere() {
    Path folder = dir.resolve("projects/api");
    ProjectConfig api =
        clonedProject().withUrl(origin.toString()).withPath(folder.toString()).build();
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(Map.of("api", api)));

    JobOutcome outcome = job.run();

    assertThat(folder.resolve("f.txt")).hasContent("base");
    assertThat(reach.standing()).isEmpty();
    assertThat(outcome).isEqualTo(JobOutcome.ran());
  }

  @Test
  void clonesNothingWhereTheProjectsPathExists() throws Exception {
    Path existing = Files.createDirectories(dir.resolve("mine"));
    ProjectConfig api =
        clonedProject().withUrl(origin.toString()).withPath(existing.toString()).build();
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(Map.of("api", api)));

    job.run();

    assertThat(existing).isEmptyDirectory();
    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void marksTheBoardsHeadWithTheProjectAndCauseWhereTheUrlCannotBeClonedAndClonesTheOthers() {
    Path bad = dir.resolve("projects/bad");
    Path good = dir.resolve("projects/good");
    Map<String, ProjectConfig> both = new LinkedHashMap<>();
    both.put(
        "bad",
        clonedProject()
            .withUrl(dir.resolve("gone.git").toString())
            .withPath(bad.toString())
            .build());
    both.put("good", clonedProject().withUrl(origin.toString()).withPath(good.toString()).build());
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(both));

    JobOutcome outcome = job.run();

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.host()).isEqualTo("bad");
          assertThat(lost.said()).isNotBlank();
        });
    assertThat(bad).doesNotExist();
    assertThat(good.resolve("f.txt")).exists();
    assertThat(outcome).isEqualTo(JobOutcome.faulted(reach.standing().getFirst().said()));
  }

  @Test
  void endsTheRunWithTheFailureOfTheConfigurationItCannotRead() {
    when(config.load()).thenThrow(new ConfigSource.Unreadable("jagt.yml unreadable", null));

    assertThatThrownBy(job::run).isInstanceOf(ConfigSource.Unreadable.class);
  }

  @Test
  void isolatesTheFailureOfTheConfigurationItCannotReadAtStart() {
    when(config.load()).thenThrow(new ConfigSource.Unreadable("jagt.yml unreadable", null));

    job.cloneAtStart();

    assertThat(faults.causes()).containsExactly("jagt.yml unreadable");
  }

  @Test
  void clearsTheMarkWhenTheNextRunClones() {
    Path folder = dir.resolve("projects/api");
    Path later = dir.resolve("later.git");
    ProjectConfig api =
        clonedProject().withUrl(later.toString()).withPath(folder.toString()).build();
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(Map.of("api", api)));
    job.run();
    runner.run(
        dir, TIMEOUT, List.of("git", "clone", "-q", "--bare", origin.toString(), later.toString()));

    job.run();

    assertThat(reach.standing()).isEmpty();
    assertThat(folder.resolve("f.txt")).exists();
  }

  @Test
  void reportsCloningWhileOneProjectIsClonedAndNotBeforeNorAfter() {
    Processes processes = mock(Processes.class);
    ProjectClonesJob watched =
        new ProjectClonesJob(config, new ProjectCloner(processes), reach, faults);
    AtomicBoolean duringTheClone = new AtomicBoolean();
    when(processes.run(any(), any(), anyMap(), anyList()))
        .thenAnswer(_ -> {
          duringTheClone.set(watched.cloning());
          return new Processes.Result(0, "", "");
        });
    ProjectConfig api =
        clonedProject()
            .withUrl(origin.toString())
            .withPath(dir.resolve("projects/api").toString())
            .build();
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(Map.of("api", api)));
    boolean before = watched.cloning();

    watched.run();

    assertThat(before).isFalse();
    assertThat(duringTheClone).isTrue();
    assertThat(watched.cloning()).isFalse();
  }

  @Test
  void reportsNotCloningWhereNoProjectIsMissing() throws Exception {
    Processes processes = mock(Processes.class);
    ProjectClonesJob watched =
        new ProjectClonesJob(config, new ProjectCloner(processes), reach, faults);
    AtomicBoolean duringTheRun = new AtomicBoolean(true);
    when(config.load())
        .thenAnswer(_ -> {
          duringTheRun.set(watched.cloning());
          return ConfigFile.defaults();
        });

    watched.run();

    assertThat(duringTheRun).isFalse();
  }
}
