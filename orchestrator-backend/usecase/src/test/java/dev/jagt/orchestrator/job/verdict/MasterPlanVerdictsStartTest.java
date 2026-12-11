package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPlanVerdictsStartTest {

  @TempDir private Path root;

  private FakeMasterPlanVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterPlanVerdictWorld(root);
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
