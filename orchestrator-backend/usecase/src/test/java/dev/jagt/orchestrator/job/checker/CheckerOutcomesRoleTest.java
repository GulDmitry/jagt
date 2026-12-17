package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CheckerOutcomesRoleTest {

  @TempDir private Path root;

  @ParameterizedTest
  @CsvSource({"audit", "acceptance"})
  void sendsTheNotMetRoundUnderTheCheckerThatFoundIt(String id) throws Exception {
    StateService state = stateService().withRoot(root).build();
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
    CheckerOutcomes checker = checkerOutcomes().withRoleFile(roleFile).build(relay, root, state);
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
}
