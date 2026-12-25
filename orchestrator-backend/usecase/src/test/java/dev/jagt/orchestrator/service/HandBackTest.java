package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.protocol.plan.PlanProbes;
import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.service.plan.StackOrder;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HandBackTest {

  @TempDir private Path root;

  private final HandBack planner =
      new HandBack(
          mock(WorktreeChanges.class),
          mock(Rounds.class),
          mock(ConfigService.class),
          mock(StackOrder.class));

  @ParameterizedTest
  @CsvSource({
    "judge,none,REVIEW_PENDING,true",
    "act,none,REVIEW_PENDING,true",
    "off,none,REVIEW_PENDING,false",
    "act,review,REVIEW_PENDING,false",
    "act,review,VERIFYING,false",
    "act,review,PLAN_PENDING,true"
  })
  void readsWhatTheMasterRunsOnAndMineDoesNotKeep(
      String mode, String mine, TaskStatus status, boolean expected) {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ArbiterConfig(mode, null, null, List.of(mine), null)));
    HandBack handBack =
        new HandBack(
            mock(WorktreeChanges.class), mock(Rounds.class), config, mock(StackOrder.class));

    assertThat(handBack.arbiterReads(status)).isEqualTo(expected);
  }

  @Test
  void refusesPlanPutUpWithNoPlanFile() {
    PlanProbes.Read read =
        planner.planProbes(
            TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build());

    assertThat(read.probes()).isEmpty();
    assertThat(read.violations()).singleElement().asString().contains("## Acceptance criteria");
  }

  @Test
  void refusesPlanFileJagtCannotRead() throws IOException {
    Path plan = Files.writeString(root.resolve("plan.md"), "1. tag v1");
    assertThat(plan.toFile().setReadable(false)).isTrue();

    PlanProbes.Read read =
        planner.planProbes(
            TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build());

    assertThat(read.violations()).singleElement().asString().contains("jagt could not read it");
  }

  @Test
  void refusesPlanOfSeveralRepositoryTaskThatNamesNoRepositories() throws IOException {
    Files.writeString(root.resolve("plan.md"), "## Acceptance criteria\n- [here] it works\n");
    TaskState task =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .repos(
                List.of(
                    new TaskRepo("api", root.toString(), null, null),
                    new TaskRepo("web", root.toString(), null, null)))
            .build();

    PlanProbes.Read read = planner.planProbes(task);

    assertThat(read.violations()).singleElement().asString().contains("## Repositories");
  }

  @Test
  void refusesProbeNamingRepositoryTheTaskLacks() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] it works

        ```probes
        command repo=front npm test
        ```
        """);

    PlanProbes.Read read =
        planner.planProbes(
            TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build());

    assertThat(read.violations())
        .singleElement()
        .asString()
        .contains("command repo=front npm test")
        .contains("proj");
  }

  @Test
  void acceptsProbeNamingRepositoryOfTheTask() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] it works

        ## Repositories
        - [changed] proj
        - [unaffected: no UI change] front

        ```probes
        command repo=front npm test
        ```
        """);
    TaskState task =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .repos(
                List.of(
                    new TaskRepo("proj", root.toString(), null, null),
                    new TaskRepo("front", root.toString(), null, null)))
            .build();

    PlanProbes.Read read = planner.planProbes(task);

    assertThat(read.violations()).isEmpty();
  }

  @Test
  void acceptsProbeNamingChangedRepositoryOfTaskWithNoRepositoryYet() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] it works

        ## Repositories
        - [changed] api

        ```probes
        command repo=api npm test
        ```
        """);
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
            .repos(List.of(TaskRepo.of(null, root.toString())))
            .build();

    PlanProbes.Read read = planner.planProbes(task);

    assertThat(read.violations()).isEmpty();
  }

  @Test
  void refusesProbeNamingNoChangedRepositoryOfTaskWithNoRepositoryYet() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] it works

        ## Repositories
        - [changed] api

        ```probes
        command repo=front npm test
        ```
        """);
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
            .repos(List.of(TaskRepo.of(null, root.toString())))
            .build();

    PlanProbes.Read read = planner.planProbes(task);

    assertThat(read.violations())
        .singleElement()
        .asString()
        .contains("command repo=front npm test")
        .contains("api");
  }

  @Test
  void owesVerificationForProjectListingRequiredCheckWithNoVerifyCommand() {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        TestProjectConfigBuilder.projectConfig()
                            .withRequiredChecks(List.of("e2e"))
                            .build())));
    HandBack handBack =
        new HandBack(
            mock(WorktreeChanges.class), mock(Rounds.class), config, mock(StackOrder.class));

    boolean owed =
        handBack.verificationOwed(
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    assertThat(owed).isTrue();
  }

  @Test
  void owesNoVerificationForProjectListingNeitherCommandNorRequiredCheck() {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("proj", TestProjectConfigBuilder.projectConfig().build())));
    HandBack handBack =
        new HandBack(
            mock(WorktreeChanges.class), mock(Rounds.class), config, mock(StackOrder.class));

    boolean owed =
        handBack.verificationOwed(
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    assertThat(owed).isFalse();
  }

  @Nested
  class WhereNoProjectIsConfigured {

    private HandBack handBack;

    @BeforeEach
    void readsAnEmptyProjectConfiguration() throws IOException {
      ConfigService config =
          configService()
              .withRoot(root)
              .withYaml("orchestrator:\n  projects: {}\n")
              .build(mock(AgentTranscript.class));
      handBack =
          new HandBack(
              mock(WorktreeChanges.class), mock(Rounds.class), config, mock(StackOrder.class));
    }

    @Test
    void owesNoVerificationForProjectTheConfigurationNoLongerNames() {
      boolean owed =
          handBack.verificationOwed(
              TaskStateBuilder.of("gone", "/wt", TaskStatus.IN_PROGRESS).build());

      assertThat(owed).isFalse();
    }

    @Test
    void owesVerificationForTaskCarryingProbesWhereNoProjectCommandIsConfigured() {
      boolean owed =
          handBack.verificationOwed(
              TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                  .gate(
                      gb -> gb.probes(List.of(Probe.specified(Probe.Kind.REF, List.of("main"), 0))))
                  .build());

      assertThat(owed).isTrue();
    }
  }
}
