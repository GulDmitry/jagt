package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPlanVerdictsTest {

  @TempDir private Path root;

  private FakeMasterPlanVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterPlanVerdictWorld(root);
  }

  @Test
  void relaysNothingOfPlanTheHumanMovedWhileTheMasterRead() throws Exception {
    TaskState read = TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    world.getState().putTask("ABC-1", read);
    world
        .getState()
        .updateTask(
            "ABC-1",
            live ->
                live.withStatus(TaskStatus.IN_PROGRESS, null, 6_000)
                    .withWork(
                        w -> w.withTurn(new Turn("plan", 6, "d", 6_000, Map.of(), List.of()))));

    assertThatThrownBy(() ->
            world
                .getVerdicts()
                .holds(
                    "ABC-1",
                    read,
                    new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 0, ""),
                    new ConfigFile.ArbiterConfig("act", null, null, List.of(), null)))
        .isInstanceOf(TaskMovedOn.class);

    verify(world.getSessions(), never()).writeTaskContext(anyString(), anyString());
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void startsTheSessionOnPlanTheMasterFoundHolds() throws Exception {
    world.getState().putTask("ABC-1", world.getPlainPlan());

    boolean moved =
        world
            .getVerdicts()
            .holds("ABC-1", world.getPlainPlan(), world.getPlanHolds(), world.getActing());

    assertThat(moved).isTrue();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns("master: the plan holds", taskState -> taskState.standing().message());
  }

  @Test
  void returnsToTheSessionPlanNamingProjectJagtLacksInsteadOfAskingTheHuman() throws Exception {
    TaskState planned =
        TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
            .repos(List.of(TaskRepo.of(null, root.toString())))
            .ticket(tb -> tb.alias("a1"))
            .build();
    world.getState().putTask("ABC-1", planned);
    when(world.getPlan().settle("ABC-1"))
        .thenThrow(new Unplaceable(List.of("billing"), List.of("api")));

    boolean moved =
        world.getVerdicts().holds("ABC-1", planned, world.getPlanHolds(), world.getActing());

    assertThat(moved).isTrue();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(AgentReport.PLAIN, taskState -> taskState.standing().report())
        .returns(true, taskState -> taskState.placement().unplaced());
    verify(world.getSessions())
        .writeTaskContext(
            eq("ABC-1"), contains("billing, which jagt cannot place; registered: api"));
  }

  @Test
  void opensTheGateOfAnAutoplannedTaskWhenTheMasterFindsThePlanHolds() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build();
    world.getState().putTask("ABC-1", planned);

    world.getVerdicts().holds("ABC-1", planned, world.getPlanHolds(), world.getActing());

    assertThat(world.getState().task("ABC-1").orElseThrow().gate().planGate())
        .isEqualTo(PlanGate.OPEN);
  }

  @Test
  void answersThePlansQuestionWithTheDecisionBeforeStartingTheSession() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.message("admins only or every user?").report(AgentReport.QUESTION))
            .build();
    world.getState().putTask("ABC-1", planned);

    world
        .getVerdicts()
        .holds(
            "ABC-1",
            planned,
            new MasterVerdict(
                ReviewKind.READY,
                List.of(),
                List.of(
                    new RoleFinding(
                        "planner",
                        new Finding(
                            "",
                            "the endpoint is for admins only, as the ticket says",
                            "decided",
                            "noise",
                            "",
                            "scope"))),
                List.of(),
                1,
                ""),
            world.getActing());

    verify(world.getSessions()).writeTaskContext(eq("ABC-1"), contains("answered your question"));
    verify(world.getSessions())
        .writeTaskContext(
            eq("ABC-1"), contains("the endpoint is for admins only, as the ticket says"));
    verify(world.getSessions()).writeTaskContext(eq("ABC-1"), contains("the plan holds."));
  }

  @Test
  void startsNothingOnPlanTheSessionWasAlreadyToldHolds() throws Exception {
    world.getState().putTask("ABC-1", world.getPlainPlan());

    boolean moved =
        world
            .getVerdicts()
            .holds(
                "ABC-1", world.getPlainPlan(), world.getPlanHolds(), world.getActingNoKeepList());

    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.PLAN_PENDING);
  }

  @Test
  void startsNoSessionOnPlanWhereNoMasterCaseAllowsTheApproval() throws Exception {
    Files.delete(root.resolve("roles/master/cases.md.dist"));
    world.getState().putTask("ABC-1", world.getPlainPlan());

    boolean moved =
        world
            .getVerdicts()
            .holds("ABC-1", world.getPlainPlan(), world.getPlanHolds(), world.getActing());

    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.PLAN_PENDING);
  }

  @Test
  void movesNothingOfPlanThatIsGoneFromTheState() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.PLAN_PENDING).build();

    boolean moved =
        world
            .getVerdicts()
            .holds(
                "ABC-1",
                task,
                new MasterVerdict(
                    ReviewKind.READY,
                    List.of(
                        new RoleFinding(
                            "developer",
                            new Finding("Foo.java", "wrong", "", "blocking", "", "behaviour"))),
                    List.of(),
                    List.of(),
                    1,
                    ""),
                world.getActingNoKeepList());

    assertThat(moved).isFalse();
  }
}
