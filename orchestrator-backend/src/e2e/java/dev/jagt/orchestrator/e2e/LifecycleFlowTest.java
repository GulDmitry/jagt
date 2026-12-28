package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class LifecycleFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final LifecycleWorldModel world;

  @Autowired
  LifecycleFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new LifecycleWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void oneProject() throws IOException {
    world.writesOneProject();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @Test
  void everyBasicStepHasRowOrReasonedExclusion() {
    Set<Object> rows =
        Stream.of(
                LifecycleRowsWorldModel.misreports(),
                LifecycleRowsWorldModel.silentRetries(),
                LifecycleRowsWorldModel.plans(),
                LifecycleRowsWorldModel.ships(),
                LifecycleRowsWorldModel.deploys(),
                LifecycleRowsWorldModel.reverts(),
                LifecycleRowsWorldModel.stopsAndLifts())
            .flatMap(rowsOfOneSource -> rowsOfOneSource.map(row -> row.get()[5]))
            .collect(Collectors.toSet());

    assertThat(rows).doesNotContainAnyElementsOf(LifecycleRowsWorldModel.EXCLUDED.keySet());
    assertThat(
            Stream.concat(rows.stream(), LifecycleRowsWorldModel.EXCLUDED.keySet().stream())
                .collect(Collectors.toSet()))
        .isEqualTo(LifecycleRowsWorldModel.STEPS);
    assertThat(LifecycleRowsWorldModel.EXCLUDED.values()).noneMatch(String::isBlank);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#plans")
  void planWaitsForApprovalWhateverTheAgentReportsNext(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    world.getProvisioning().initializeTask(newTask().withTask(LifecycleWorldModel.TASK).build());
    Files.writeString(
        world.getFlow().paths().worktree().resolve("plan.md"),
        "## Acceptance criteria\n\n- [here] Widget left.\n");
    world.getFlow().agent().agentReports("PLAN_PENDING", "plan written", "");

    world.getFlow().agent().agentSays(report, "handing back", "");

    assertThat(world.getFlow().awaits().task().standing().status()).isEqualTo(expected);
  }
}
