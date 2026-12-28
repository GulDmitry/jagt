package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.CaseDoor.Admission;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CaseDoorTest {

  @TempDir private Path root;

  private StateService state;
  private CaseDoor door;

  private static final String SHIP_CASE =
      "## ship\n\nmove: ship\nat: REVIEW_PENDING\nby: master\nThe Master ships it.\n";

  @BeforeEach
  void wireState() {
    state = stateService().withRoot(root).build();
    door =
        caseDoor()
            .withRoot(root)
            .build(
                state,
                taskStops()
                    .withRoot(root)
                    .withProfile(
                        new ConfigFile.ArbiterConfig(
                                "act",
                                null,
                                null,
                                List.of("scope", "plan", "replan", "deploy", "revert"),
                                null)
                            .profile())
                    .doors(state, new FakeClock()),
                new FakeClock());
  }

  @Nested
  class MasterPressRules {
    @Test
    void letsAnyPressThroughThatTheMasterDidNotMake() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      assertThat(door.presses("ABC-42", TaskAction.DONE)).isTrue();
      assertThat(door.presses("ABC-42", "ship")).isTrue();
      assertThat(CaseDoor.byTheArbiter()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
      "TRUST, trust",
      "LIFT, lift",
      "PAUSE, pause",
      "DONE, done",
      "REMOVE_REPO, remove-repo"
    })
    void letsTheMasterPressVerbOnceReservedForHumanWhereCaseAllowsIt(TaskAction action, String move)
        throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(
          root.resolve("roles/master/cases.md"),
          "## verb\n\nmove: " + move + "\nat: any\nby: master\nThe Master presses it.\n");
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      boolean admitted =
          OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", action));

      assertThat(admitted).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"DONE, done", "LIFT, lift", "TRUST, trust", "APPROVE_PLAN, plan", "ADD_REPO, repo"})
    void refusesTheMasterVerbItsHumanKeepsInMine(TaskAction action, String mine) {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
      CaseDoor door =
          caseDoor()
              .withRoot(root)
              .build(
                  state,
                  taskStops()
                      .withRoot(root)
                      .withProfile(
                          new ConfigFile.ArbiterConfig("act", null, null, List.of(mine), null)
                              .profile())
                      .doors(state, new FakeClock()),
                  new FakeClock());

      assertThatThrownBy(
              () -> OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", action)))
          .isInstanceOfSatisfying(
              Refusal.class,
              refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.NOT_AVAILABLE));
    }

    @Test
    void letsTheMasterPressVerbCaseAllowsAtTheTasksStatus() throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(root.resolve("roles/master/cases.md"), SHIP_CASE);
      state.putTask(
          "ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());

      boolean byVerb =
          OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", TaskAction.SHIP));
      boolean byMove = OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", "ship"));

      assertThat(byVerb).isTrue();
      assertThat(byMove).isTrue();
      assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    }

    @Test
    void refusesTheVerbNoMasterCaseAllowsAtTheStatusAndLeavesTheTaskRunning() throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(root.resolve("roles/master/cases.md"), SHIP_CASE);
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      boolean byVerb =
          OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", TaskAction.SHIP));

      assertThat(byVerb).isFalse();
      assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
      assertThat(root.resolve("records/misses.jsonl"))
          .content()
          .contains("ABC-42", "ship", "master");
    }

    @Test
    void owesTheMissToTheRowWhereHumanSetsOffStepNoCaseNamesAtItsStatus() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.writeString(
          root.resolve("roles/session/cases.md"),
          """
          ## round

          step: acceptance-round
          at: DEPLOYED
          by: human
          replies: IN_PROGRESS; plain
          The human sends the rows.
          """);
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      Admission result =
          OriginContext.as(ActionOrigin.BOARD, () -> door.opens("ABC-42", Step.ACCEPTANCE_ROUND));

      assertThat(result.admitted()).isFalse();
      assertThat(state.task("ABC-42").orElseThrow().work().stop()).isNull();
      assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop())
          .extracting(TaskStop::trigger)
          .isEqualTo(TaskStop.Trigger.MISS);
    }

    @Test
    void refusesTheMasterMoveNoCaseAllowsAtTheTasksStatus() throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(root.resolve("roles/master/cases.md"), SHIP_CASE);
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      boolean byMove = OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", "ship"));

      assertThat(byMove).isFalse();
    }
  }

  @Nested
  class PlanAndLiftRefusals {
    @Test
    void refusesTheMasterLaterPlanApprovalItsHumanKeepsAsReplan() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .gate(gb -> gb.planApproved(true))
              .build());
      CaseDoor door =
          caseDoor()
              .withRoot(root)
              .build(
                  state,
                  taskStops()
                      .withRoot(root)
                      .withProfile(
                          new ConfigFile.ArbiterConfig("act", null, null, List.of("replan"), null)
                              .profile())
                      .doors(state, new FakeClock()),
                  new FakeClock());

      assertThatThrownBy(() ->
              OriginContext.as(
                  ActionOrigin.MASTER, () -> door.presses("ABC-42", TaskAction.APPROVE_PLAN)))
          .isInstanceOfSatisfying(
              Refusal.class,
              refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.NOT_AVAILABLE));
    }

    @Test
    void refusesTheMasterLiftOnceItsOneLiftSinceTheHumansLastIsSpent() throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(
          root.resolve("roles/master/cases.md"),
          "## verb\n\nmove: lift\nat: any\nby: master\nThe Master presses it.\n");
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.master(Master.defaults().withLiftedStops(1)))
              .build());

      assertThatThrownBy(() ->
              OriginContext.as(ActionOrigin.MASTER, () -> door.presses("ABC-42", TaskAction.LIFT)))
          .isInstanceOfSatisfying(
              Refusal.class,
              refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.NOT_AVAILABLE));
    }
  }

  @Nested
  class CaseOriginAndChecker {
    @Test
    void knowsTheMasterByTheOriginTheCallRunsUnder() {
      assertThat(OriginContext.as(ActionOrigin.MASTER, CaseDoor::byTheArbiter)).isTrue();
      assertThat(OriginContext.as(ActionOrigin.BOARD, CaseDoor::byTheArbiter)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"audit, audit, true", "acceptance, audit, false", "acceptance, acceptance, true"})
    void sendsCheckerRoundOnlyWhereCaseNamesThatChecker(
        String caseBy, String checker, boolean admitted) throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.writeString(
          root.resolve("roles/session/cases.md"),
          "## round\n\nstep: acceptance-round\nat: DEPLOYED\nby: "
              + caseBy
              + "\nreplies: IN_PROGRESS; plain\nThe checker sends its rows back.\n");
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

      Admission result =
          OriginContext.asChecker(checker, () -> door.opens("ABC-42", Step.ACCEPTANCE_ROUND));

      assertThat(result.admitted()).isEqualTo(admitted);
    }
  }
}
