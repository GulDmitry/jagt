package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TaskStateTest {

  @Test
  void writesRepositoriesAsListAndReadsThemBack() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(
                List.of(TaskRepo.of("php", "/wt/ABC-1-php"), TaskRepo.of("java", "/wt/ABC-1-java")))
            .ticket(tb -> tb.alias("a1").title("contract change"))
            .build();
    JsonMapper mapper = new JsonMapper();

    String json = mapper.writeValueAsString(task);
    TaskState reread = mapper.readValue(json, TaskState.class);

    assertThat(json)
        .contains("\"repos\"")
        .doesNotContain("\"worktreePath\":\"/wt/ABC-1-php\",\"project\"");
    assertThat(reread.placement().projects()).containsExactly("php", "java");
    assertThat(reread.placement().worktreePath()).isEqualTo("/wt/ABC-1-php");
  }

  @Test
  void listsOnlyTheRepositoriesThatCarryProjectName() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(
                List.of(
                    TaskRepo.of("php", "/wt/php"),
                    TaskRepo.of(null, "/wt/x"),
                    TaskRepo.of(" ", "/wt/y")))
            .build();

    assertThat(task.placement().projects()).containsExactly("php");
  }

  @Test
  void readsBackEveryFieldItWroteIncludingWhatAnEarlierFileCouldOmit() {
    JsonMapper mapper = new JsonMapper();
    TaskState written =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(
                c -> c.withChecksUnread(new ChecksUnread(1_000, "list_pipelines: 403 Forbidden")))
            .withGate(
                g -> g.withProbes(List.of(Probe.specified(Probe.Kind.COMMAND, List.of("make"), 0))))
            .withGate(g -> g.refused(RefusalKind.GIT_STATE));

    TaskState read = mapper.readValue(mapper.writeValueAsString(written), TaskState.class);

    assertThat(read.checks().checksUnread())
        .containsExactly(new ChecksUnread(1_000, "list_pipelines: 403 Forbidden"));
    assertThat(read.gate().probes()).hasSize(1);
    assertThat(read.gate().refusals()).containsEntry(RefusalKind.GIT_STATE, 1);
    assertThat(read.standing().history()).hasSize(1);
  }

  @Test
  void readsBackTheInstructionsTheSessionStillOwes() {
    JsonMapper mapper = new JsonMapper();
    TaskState written =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withInstructions(i -> i.added("Build the export.", Placement.STANDING, 1_000));

    TaskState read = mapper.readValue(mapper.writeValueAsString(written), TaskState.class);

    assertThat(read.instructions().standing())
        .extracting(Instruction::text)
        .containsExactly("Build the export.");
  }

  @Test
  void recordsWhatJagtFoundAboutTaskWithoutCountingItAsTheAgentMoving() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .standing(sb -> sb.lastActiveAt(1_000))
            .build();
    AgentSpend spend = AgentSpend.NONE.plus(TokenUsage.ofCall(10, 0, 5, 0), "log", 7);
    GitTrust trust = GitTrust.of(Map.of("main", "abc"));
    List<Probe> probes = List.of(Probe.specified(Probe.Kind.REF, List.of("main"), 0));

    TaskState found =
        task.withGate(g -> g.withAgentSpend(spend))
            .withGate(g -> g.withGitTrust(trust))
            .withGate(g -> g.withProbes(probes))
            .withRound(r -> r.withApproved(true))
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(1_000, "")));

    assertThat(found.gate().agentSpendOrNone()).isEqualTo(spend);
    assertThat(found.gate().gitTrust()).isEqualTo(trust);
    assertThat(found.gate().probes()).isEqualTo(probes);
    assertThat(found.round().approved()).isTrue();
    assertThat(found.checks().unread()).isTrue();
    assertThat(found.standing().lastActiveAt()).isEqualTo(1_000);
  }

  @Test
  void movesThePrimaryToTheNextRepositoryWhenThePrimaryLeaves() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("api", "/wt-api"), TaskRepo.of("web", "/wt-web")))
            .build();

    assertThat(task.withRepos(r -> r.withoutRepo("api")).project()).isEqualTo("web");
  }

  @Test
  void keepsTheOnlyRepositoryOfTheTask() {
    TaskState task = TaskStateBuilder.of("api", "/wt-api", TaskStatus.IN_PROGRESS).build();

    assertThat(task.withRepos(r -> r.withoutRepo("api")).placement().projects())
        .containsExactly("api");
  }

  @Test
  void holdsNoRepositoryUntilProjectIsRegistered() {
    assertThat(
            TaskStateBuilder.of(null, null, TaskStatus.NEW)
                .repos(List.of(TaskRepo.of(null, "/scratch/ABC-1")))
                .build()
                .placement()
                .unplaced())
        .isTrue();
    assertThat(TaskStateBuilder.of("api", "/wt", TaskStatus.NEW).build().placement().unplaced())
        .isFalse();
  }

  @Test
  void holdsNoRequestForProjectWhenTheTaskHasNoRepository() {
    TaskState task = TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS).build();

    assertThat(task.placement().reviewRequestOf("api")).isEmpty();
  }
}
