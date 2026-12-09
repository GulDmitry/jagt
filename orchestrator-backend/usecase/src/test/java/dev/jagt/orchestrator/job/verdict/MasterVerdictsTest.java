package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsTest {

  @TempDir private Path root;

  private FakeMasterVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterVerdictWorld(root);
  }

  @Test
  void sendsRoundThatIsNotReadyBackToWhoeverWroteTheCode() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getVerdicts()
        .act("ABC-1", world.getReviewPending(), world.getGuardInverted(), world.getActing());

    verify(world.getSessions()).writeTaskContext(eq("ABC-1"), contains("the guard is inverted"));
    verify(world.getShip(), never()).ship(anyString(), any());
  }

  @Test
  void takesNotReadyRoundBackToWorkSoTheFixedOneIsReadAgain() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    boolean moved =
        world
            .getVerdicts()
            .act("ABC-1", world.getReviewPending(), world.getGuardInverted(), world.getActing());

    assertThat(moved).isTrue();
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void signsTheMoveItsVerdictTookAsTheMasters() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getVerdicts()
        .act("ABC-1", world.getReviewPending(), world.getGuardInverted(), world.getActing());

    assertThat(world.getState().task("ABC-1").orElseThrow().standing().history().getLast().origin())
        .isEqualTo(ActionOrigin.MASTER);
  }

  @Test
  void recordsMissItsVerdictSetOffAsTheMasters() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.CI_POLLING).build();
    world.getState().putTask("ABC-1", task);

    world.getVerdicts().act("ABC-1", task, world.getGuardInverted(), world.getActing());

    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .contains("\"step\":\"round-not-ready\"", "\"by\":\"master\"");
  }

  @Test
  void settlesWhatNotReadyRoundSentBackSoTheNextRoundDoesNotReopenIt() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getVerdicts()
        .act("ABC-1", world.getReviewPending(), world.getGuardInverted(), world.getActing());

    verify(world.getDecisions())
        .record(
            world.getReviewPending(), "- [developer] Foo.java — the guard is inverted (behaviour)");
  }

  @Test
  void settlesNoRequestForEvidenceSoTheSessionsAnswerCanStillChangeIt() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getReviewPending(),
            new MasterVerdict(
                ReviewKind.NOT_READY,
                List.of(
                    new RoleFinding(
                        "chaplain",
                        new Finding(
                            "Api.java",
                            "which caller still reads v2",
                            "",
                            "unproven",
                            "",
                            "behaviour")),
                    new RoleFinding(
                        "developer",
                        new Finding(
                            "Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
                List.of(),
                List.of(),
                1,
                ""),
            world.getActing());

    verify(world.getDecisions())
        .record(
            world.getReviewPending(), "- [developer] Foo.java — the guard is inverted (behaviour)");
  }

  @Test
  void keepsThePlanGateClosedWhenTheMasterSendsThePlanBack() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build();
    world.getState().putTask("ABC-1", planned);

    world
        .getVerdicts()
        .act(
            "ABC-1",
            planned,
            new MasterVerdict(
                ReviewKind.NOT_READY,
                List.of(
                    new RoleFinding(
                        "planner",
                        new Finding(
                            "plan.md", "misses the migration", "", "wrong", "", "missing"))),
                List.of(),
                List.of(),
                1,
                ""),
            world.getActing());

    assertThat(world.getState().task("ABC-1").orElseThrow().gate().planGate())
        .isEqualTo(PlanGate.REQUIRED);
  }

  @Test
  void sendsPlanThatMissesTheTicketBackToBeReworked() throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## plan-not-ready\n\nrework the plan\n");
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    world.getState().putTask("ABC-1", planned);

    world
        .getVerdicts()
        .act(
            "ABC-1",
            planned,
            new MasterVerdict(
                ReviewKind.NOT_READY,
                List.of(
                    new RoleFinding(
                        "planner",
                        new Finding(
                            "plan.md",
                            "drops the v2 route the ticket keeps",
                            "",
                            "wrong",
                            "",
                            "missing"))),
                List.of(),
                List.of(),
                1,
                ""),
            world.getJudging());

    verify(world.getSessions())
        .writeTaskContext(
            "ABC-1",
            "- [planner] plan.md — drops the v2 route the ticket keeps (missing)\n\n"
                + "rework the plan");
  }
}
