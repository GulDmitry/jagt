package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class CheckerOutcomesTest {

  @TempDir private Path root;

  private StateService state;
  private CheckerOutcomes outcomes;

  @BeforeEach
  void outcomesOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    outcomes =
        checkerOutcomes()
            .build(
                mock(StepRelay.class),
                flowReports().claims(state, new FakeClock()),
                taskStops().withRoot(root).doors(state, new FakeClock()),
                state);
  }

  @ParameterizedTest
  @CsvSource({"0123456789abcdef,PASSED,true", "fedcba9876543210,DROPPED,false"})
  void passesTheChangeOnlyWhileTheVerdictShaIsTheDeployTip(
      String tip, AcceptanceEnding ending, boolean passed) {
    TaskState task = askedDeploy().withMerge(tip).build();
    state.putTask("ABC-42", task);

    AcceptanceEnding result = outcomes.apply("ABC-42", task, acceptanceVerdict().build());

    assertThat(result).isEqualTo(ending);
    assertThat(state.task("ABC-42").orElseThrow().passedBy(Checkers.ACCEPTANCE)).isEqualTo(passed);
  }

  @Test
  void showsNoPassedLabelOnceLaterDeployMovedTheTip() {
    TaskState task =
        askedDeploy()
            .build()
            .withRole(
                Checkers.ACCEPTANCE, RoleRecord.defaults().withPassed("proj@0123456789abcdef"));

    TaskState later =
        task.withDeployment(
            new Deployment(
                2,
                List.of(Deployment.Target.of("proj", "dev").withMerge("fedcba9876543210")),
                1,
                "next"));

    assertThat(task.passedBy(Checkers.ACCEPTANCE)).isTrue();
    assertThat(later.passedBy(Checkers.ACCEPTANCE)).isFalse();
  }

  @Test
  void recordsNoRoundSentWhereTheSessionWasNotHandedTheRows() {
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);
    AcceptanceVerdict verdict =
        acceptanceVerdict()
            .withRows(
                List.of(
                    new AcceptanceVerdict.Row(
                        "login works", AcceptanceVerdict.Status.NOT_MET, "GET /me 500")))
            .build();

    AcceptanceEnding ending = outcomes.apply("ABC-42", task, verdict);

    assertThat(ending).isEqualTo(AcceptanceEnding.NOT_MET);
    assertThat(state.task("ABC-42").orElseThrow()).isEqualTo(task);
  }

  @ParameterizedTest
  @MethodSource("whatTheHumanIsAsked")
  void asksTheHumanWhatAcceptanceCouldNotProve(
      List<AcceptanceVerdict.Row> rows, String question, String asked) {
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);

    outcomes.apply(
        "ABC-42", task, acceptanceVerdict().withRows(rows).withQuestion(question).build());

    assertThat(state.task("ABC-42").orElseThrow().standing().message()).endsWith(asked);
  }

  static Stream<Arguments> whatTheHumanIsAsked() {
    AcceptanceVerdict.Row unprovable =
        new AcceptanceVerdict.Row("login works", AcceptanceVerdict.Status.UNPROVABLE, "no login");
    AcceptanceVerdict.Row met =
        new AcceptanceVerdict.Row("page opens", AcceptanceVerdict.Status.MET, "200");
    return Stream.of(
        Arguments.of(List.of(unprovable), "which user?", ":\nwhich user?"),
        Arguments.of(List.of(met, unprovable), "", ":\n- login works — unprovable: no login"),
        Arguments.of(List.of(), "", ":\nthe check named no criterion"));
  }

  @ParameterizedTest
  @CsvSource({"audit", "acceptance"})
  void sendsTheNotMetRoundUnderTheCheckerThatFoundIt(String id) throws Exception {
    Path roleFile = root.resolve("role.yml");
    Files.writeString(
        roleFile,
        Files.readString(Path.of("../../roles/acceptance/role.yml.dist"))
            .replace("id: acceptance", "id: " + id));
    StepRelay relay = mock(StepRelay.class);
    List<String> sentUnder = new ArrayList<>();
    when(relay.relay(
            eq("ABC-42"),
            eq(Step.ACCEPTANCE_ROUND),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(StepRelay.Claim.class)))
        .thenAnswer(_ -> {
          sentUnder.add(OriginContext.current() + "/" + OriginContext.checker());
          return false;
        });
    CheckerOutcomes checker =
        checkerOutcomes()
            .withRoleFile(roleFile)
            .build(
                relay,
                flowReports().claims(state, new FakeClock()),
                taskStops().withRoot(root).doors(state, new FakeClock()),
                state);
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);
    AcceptanceVerdict verdict =
        acceptanceVerdict()
            .withRows(
                List.of(
                    new AcceptanceVerdict.Row(
                        "login works", AcceptanceVerdict.Status.NOT_MET, "GET /me 500")))
            .build();

    checker.apply("ABC-42", task, verdict);

    assertThat(sentUnder).containsExactly("ACCEPTANCE/" + id);
  }

  @Test
  void stopsOnTheReadEndedStopNamingTheMissingInputNeverOnFailedCheck() {
    state.putTask("ABC-42", askedDeploy().build());
    CheckerOutcomes checker =
        checkerOutcomes()
            .build(
                mock(StepRelay.class),
                flowReports().claims(state, new FakeClock()),
                taskStops().withRoot(root).doors(state, new FakeClock()),
                state);

    checker.unread("ABC-42", "ticket");

    TaskStop stop = Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().stop());
    assertThat(stop.trigger()).isEqualTo(TaskStop.Trigger.ACCEPTANCE_UNREAD);
    assertThat(stop.evidence()).isEqualTo("no ticket to check against");
  }

  @Test
  void endsTheStopOnTheReadThatFindsTheInputs() {
    state.putTask(
        "ABC-42",
        askedDeploy()
            .build()
            .withStop(new TaskStop(TaskStop.Trigger.ACCEPTANCE_UNREAD, 1, "no ticket")));
    CheckerOutcomes checker =
        checkerOutcomes()
            .build(
                mock(StepRelay.class),
                flowReports().claims(state, new FakeClock()),
                taskStops().withRoot(root).doors(state, new FakeClock()),
                state);

    checker.inputsRead("ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }
}
