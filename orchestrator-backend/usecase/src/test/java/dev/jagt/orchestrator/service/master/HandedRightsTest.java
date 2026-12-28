package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandedRightsTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private StateService state;
  private HandedRights rights;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build());
    state.putTask("ABC-2", TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build());
    when(config.load()).thenReturn(ConfigFile.defaults());
    rights = new HandedRights(state, config);
  }

  @Test
  @Tag("scenario:master/a-plan-in-act")
  void handsTheRightOnTheNamedTaskAlone() {
    rights.run("ABC-1 replan");

    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().handed())
        .containsExactly("replan");
    assertThat(state.task("ABC-2").orElseThrow().work().arbiterOrNone().handed()).isEmpty();
  }

  @Test
  void answersThatTheRightIsTheMastersWhereItIsHanded() {
    String answer = rights.run("ABC-1 replan");

    assertThat(answer).startsWith("replan on ").endsWith(" is the Master's.");
  }

  @Test
  void answersThatTheRightIsTheHumansAgainWhereItIsTakenBack() {
    rights.run("ABC-1 replan");

    String answer = rights.run("ABC-1 replan back");

    assertThat(answer).startsWith("replan on ").endsWith(" is yours again.");
  }

  @Test
  @Tag("scenario:master/a-plan-in-act")
  void takesTheRightBackWhereTheHumanSaysBack() {
    rights.run("ABC-1 replan");
    rights.run("ABC-1 replan back");

    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().handed()).isEmpty();
  }

  @Test
  @Tag("scenario:master/a-plan-in-act")
  void refusesRightMineDoesNotKeep() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ArbiterConfig("act", null, null, List.of("deploy"), null)));

    assertThatThrownBy(() -> rights.run("ABC-1 replan")).isInstanceOf(Refusal.class);
  }

  @Test
  @Tag("scenario:master/a-plan-in-act")
  void refusesRightNoPlanDecisionReadsPerTask() {
    assertThatThrownBy(() -> rights.run("ABC-1 deploy")).isInstanceOf(Refusal.class);
  }

  @Test
  void refusesTaskThatDoesNotExist() {
    assertThatThrownBy(() -> rights.run("ABC-9 replan")).isInstanceOf(Refusal.class);
  }

  @Test
  void refusesLineNamingNoRight() {
    assertThatThrownBy(() -> rights.run("ABC-1")).isInstanceOf(Refusal.class);
  }
}
