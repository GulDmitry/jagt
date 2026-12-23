package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestProbedTaskBuilder.probedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.gate.ToolGate;
import dev.jagt.orchestrator.service.plan.PlanProbing;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class VerificationTest {

  private final ConfigService config = mock(ConfigService.class);
  private final Processes processes = mock(Processes.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final WorktreeDiffs diffs = mock(WorktreeDiffs.class);
  private final Verification verification =
      new Verification(
          config,
          processes,
          new PlanProbing(processes, new ToolGate(List.of()), mock(WorktreeContainers.class), 8290),
          changes,
          diffs);
  private final ConfigFile gradleProject =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  TestProjectConfigBuilder.projectConfig()
                      .withVerifyCommand(List.of("./gradlew", "test"))
                      .build()));
  private final ConfigFile npmProject =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  TestProjectConfigBuilder.projectConfig()
                      .withVerifyCommand(List.of("npm", "test"))
                      .build()));
  private final ConfigFile npmProjectRequiringE2e =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  TestProjectConfigBuilder.projectConfig()
                      .withVerifyCommand(List.of("npm", "test"))
                      .withRequiredChecks(List.of("e2e"))
                      .build()));
  private final ConfigFile npmProjectRequiringE2eAndLint =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  TestProjectConfigBuilder.projectConfig()
                      .withVerifyCommand(List.of("npm", "test"))
                      .withRequiredChecks(List.of("e2e", "lint"))
                      .build()));
  private final ConfigFile commandlessProjectRequiringE2e =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  TestProjectConfigBuilder.projectConfig()
                      .withRequiredChecks(List.of("e2e"))
                      .build()));
  private final ConfigFile npmProjectAndWeb =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  TestProjectConfigBuilder.projectConfig()
                      .withVerifyCommand(List.of("npm", "test"))
                      .build(),
                  "web",
                  TestProjectConfigBuilder.projectConfig()
                      .withPath("/web")
                      .withVerifyCommand(List.of("npm", "test"))
                      .build()));

  @Nested
  class VerifyCommandRun {
    @Test
    void runsNothingForProjectTheConfigurationNoLongerNames() {
      when(config.load()).thenReturn(ConfigFile.defaults().withProjects(Map.of()));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("gone", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).isEmpty();
      verifyNoInteractions(processes);
    }

    @Test
    void stopsTheVerifyCommandAfterTheMinutesTheProjectConfigures() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of(
                          "proj",
                          TestProjectConfigBuilder.projectConfig()
                              .withVerifyCommand(List.of("./gradlew", "test"))
                              .withVerifyMinutes(5)
                              .build())));
      when(processes.run(Path.of("/wt"), Duration.ofMinutes(5), List.of("./gradlew", "test")))
          .thenReturn(new Processes.Result(1, "", "red"));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).isNotEmpty();
    }

    @Test
    void stopsTheVerifyCommandAfterTwentyMinutesWhereTheProjectConfiguresNone() {
      when(config.load()).thenReturn(gradleProject);
      when(processes.run(Path.of("/wt"), Duration.ofMinutes(20), List.of("./gradlew", "test")))
          .thenReturn(new Processes.Result(1, "", "red"));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).isNotEmpty();
    }

    @Test
    void relaysTheStandardOutputOfFailedRunThatSaidNothingOnTheErrorStream() {
      when(config.load()).thenReturn(npmProject);
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(2, "2 tests failed", ""));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).contains("[proj] `npm test` exited 2\n2 tests failed");
    }

    @Test
    void reportsNoFailureWhereTheCommandPassed() {
      when(config.load()).thenReturn(npmProject);
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(0, "ok", ""));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).isEmpty();
    }

    @Test
    void reportsEveryFailingRepository() {
      when(config.load()).thenReturn(npmProjectAndWeb);
      when(processes.run(any(), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(1, "", "red"));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of(null, null, TaskStatus.VERIFYING)
                  .repos(List.of(TaskRepo.of("proj", "/wt"), TaskRepo.of("web", "/wt-web")))
                  .build(),
              () -> {});

      assertThat(failure)
          .containsExactly("[proj] `npm test` exited 1\nred", "[web] `npm test` exited 1\nred");
    }

    @Test
    void signalsBeforeEachRepositoryCommandItRuns() {
      when(config.load()).thenReturn(npmProjectAndWeb);
      when(processes.run(any(), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(0, "", ""));
      List<String> signals = new ArrayList<>();

      verification.failures(
          TaskStateBuilder.of(null, null, TaskStatus.VERIFYING)
              .repos(List.of(TaskRepo.of("proj", "/wt"), TaskRepo.of("web", "/wt-web")))
              .build(),
          () -> signals.add("signal"));

      assertThat(signals).hasSize(2);
    }
  }

  @Nested
  class RequiredCheckRun {
    @Test
    void refusesNamingTheCheckWhereAPassingRunLeftNoOutputOfIt() {
      when(config.load()).thenReturn(npmProjectRequiringE2e);
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(0, "unit ok", ""));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure)
          .containsExactly("[proj] required check `e2e` left no output in `npm test`");
    }

    @Test
    void namesOnlyTheCheckLeftWithoutOutputWhereAnotherLeftSome() {
      when(config.load()).thenReturn(npmProjectRequiringE2eAndLint);
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(0, "lint ok", ""));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure)
          .containsExactly("[proj] required check `e2e` left no output in `npm test`");
    }

    @Test
    void refusesNamingTheCheckWhereTheProjectHasNoVerifyCommand() {
      when(config.load()).thenReturn(commandlessProjectRequiringE2e);

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure)
          .containsExactly("[proj] required check `e2e` has no verifyCommand to run it");
      verifyNoInteractions(processes);
    }

    @Test
    void acceptsTheRunWhereEveryCheckLeftOutputOnEitherStream() {
      when(config.load()).thenReturn(npmProjectRequiringE2eAndLint);
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(0, "e2e ok", "lint ok"));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).isEmpty();
    }

    @Test
    void keepsTheExitFailureTextWhereTheRunFailedWithARequiredCheckListed() {
      when(config.load()).thenReturn(npmProjectRequiringE2e);
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(2, "", "red"));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure).containsExactly("[proj] `npm test` exited 2\nred");
    }
  }

  @Nested
  class VerifyFailureReport {
    @Test
    void namesTheProjectTheCommandAndTheExitOfFailedRunWithTheTailOfItsErrors() {
      when(config.load()).thenReturn(gradleProject);
      String errors =
          IntStream.rangeClosed(1, 45).mapToObj(n -> "e" + n).collect(Collectors.joining("\n"));
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("./gradlew", "test"))))
          .thenReturn(new Processes.Result(1, "out", errors));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure)
          .singleElement()
          .satisfies(text ->
              assertThat(text)
                  .startsWith("[proj] `./gradlew test` exited 1\ne6\n")
                  .endsWith("\ne45")
                  .doesNotContain("e5\n"));
    }

    @Test
    void keepsAnErrorTailOfExactlyFortyLinesWhole() {
      when(config.load()).thenReturn(gradleProject);
      String errors =
          IntStream.rangeClosed(1, 40).mapToObj(n -> "e" + n).collect(Collectors.joining("\n"));
      when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("./gradlew", "test"))))
          .thenReturn(new Processes.Result(1, "", errors));

      List<String> failure =
          verification.failures(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(failure)
          .singleElement()
          .satisfies(text -> assertThat(text).contains("exited 1\ne1\ne2\n"));
    }

    @Test
    void namesTheFilesTheFailureLiesInWhenTheTaskChangedNoneOfThem() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build();
      when(diffs.paths(task)).thenReturn(Optional.of(Map.of("proj", List.of("src/Own.ts"))));

      List<String> base =
          verification.failingOutsideTheDiff(
              task, "/wt/src/Base.ts:12: error: cannot find symbol\n/wt/src/Other.ts:7: error: x");

      assertThat(base).containsExactly("src/Base.ts", "src/Other.ts");
    }

    @Test
    void namesNoFileWhenOneOfTheFailingOnesIsTheTasksOwn() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build();
      when(diffs.paths(task)).thenReturn(Optional.of(Map.of("proj", List.of("src/Own.ts"))));

      List<String> base =
          verification.failingOutsideTheDiff(
              task, "/wt/src/Base.ts:12: error: x\n/wt/src/Own.ts:3: error: y");

      assertThat(base).isEmpty();
    }

    @Test
    void namesNoFileWhenTheOutputNamesNone() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build();
      when(diffs.paths(task)).thenReturn(Optional.of(Map.of("proj", List.of("src/Own.ts"))));

      List<String> base = verification.failingOutsideTheDiff(task, "BUILD FAILED");

      assertThat(base).isEmpty();
    }

    @Test
    void namesNoFileWhereGitCouldNotListTheChanges() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build();
      when(diffs.paths(task)).thenReturn(Optional.empty());

      List<String> base = verification.failingOutsideTheDiff(task, "/wt/src/Base.ts:12: error: x");

      assertThat(base).isEmpty();
    }
  }

  @Nested
  class ProbeRunning {
    @Test
    void runsNoProbeWhereThePlanDeclaredNone() {

      List<Probe> probed =
          verification.probed(
              "ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), () -> {});

      assertThat(probed).isEmpty();
      verifyNoInteractions(processes);
    }

    @Test
    void runsTheProbesThePlanDeclaredAndReturnsTheirResults() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      when(processes.run(any(), any(), anyMap(), eq(List.of("./scripts/check"))))
          .thenReturn(new Processes.Result(0, "", ""));

      List<Probe> probed =
          verification.probed(
              "ABC-42",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                  .gate(gb ->
                      gb.probes(
                          List.of(
                              Probe.specified(Probe.Kind.COMMAND, List.of("./scripts/check"), 0))))
                  .build(),
              () -> {});

      assertThat(probed).singleElement().extracting(Probe::passed).isEqualTo(true);
    }

    @Test
    void signalsBeforeEachProbeItRuns() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      when(processes.run(any(), any(), anyMap(), any()))
          .thenReturn(new Processes.Result(0, "", ""));
      List<String> signals = new ArrayList<>();

      verification.probed(
          "ABC-42",
          probedTask(
                  List.of(
                      Probe.specified(Probe.Kind.COMMAND, List.of("./scripts/check"), 0),
                      Probe.specified(Probe.Kind.COMMAND, List.of("./scripts/lint"), 0)))
              .build(),
          () -> signals.add("signal"));

      assertThat(signals).hasSize(2);
    }

    @Test
    void runsProbeNamingTheSecondRepositoryInThatWorktreeAndOthersInThePrimaryOne() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      when(processes.run(eq(Path.of("/wt-front")), any(), anyMap(), eq(List.of("npm", "test"))))
          .thenReturn(new Processes.Result(0, "", ""));
      when(processes.run(eq(Path.of("/wt")), any(), anyMap(), eq(List.of("./scripts/check"))))
          .thenReturn(new Processes.Result(1, "", ""));

      List<Probe> probed =
          verification.probed(
              "ABC-42",
              probedTask(
                      List.of(
                          Probe.specified(Probe.Kind.COMMAND, "front", List.of("npm", "test"), 0),
                          Probe.specified(Probe.Kind.COMMAND, List.of("./scripts/check"), 0)))
                  .build(),
              () -> {});

      assertThat(probed).extracting(Probe::passed).containsExactly(true, false);
    }
  }

  @Nested
  class ProbeRemoteRefusals {
    @Test
    void namesTheProjectsOwnRemoteWhereProbeIsRefusedForPushThatCouldSkipItsCheck() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of(
                          "proj",
                          TestProjectConfigBuilder.projectConfig()
                              .withBaseBranch("upstream/main")
                              .withRemote("upstream")
                              .build())));

      List<Probe> probed =
          verification.probed(
              "ABC-42",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                  .gate(gb ->
                      gb.probes(
                          List.of(
                              Probe.specified(
                                  Probe.Kind.COMMAND,
                                  List.of("git", "push", "--no-verify", "upstream", "ABC-42"),
                                  0))))
                  .build(),
              () -> {});

      assertThat(probed)
          .singleElement()
          .extracting(Probe::excerpt)
          .asString()
          .contains("`git push upstream ABC-42`");
    }

    @Test
    void namesTheNamedRepositorysOwnRemoteWhereItsProbeIsRefused() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of(
                          "front",
                          TestProjectConfigBuilder.projectConfig()
                              .withPath("/front")
                              .withBaseBranch("upstream/main")
                              .withRemote("upstream")
                              .build())));

      List<Probe> probed =
          verification.probed(
              "ABC-42",
              probedTask(
                      List.of(
                          Probe.specified(
                              Probe.Kind.COMMAND,
                              "front",
                              List.of("git", "push", "--no-verify", "upstream", "ABC-42"),
                              0)))
                  .build(),
              () -> {});

      assertThat(probed)
          .singleElement()
          .extracting(Probe::excerpt)
          .asString()
          .contains("`git push upstream ABC-42`");
    }
  }
}
