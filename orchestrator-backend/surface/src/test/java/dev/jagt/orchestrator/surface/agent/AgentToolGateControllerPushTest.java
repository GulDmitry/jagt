package dev.jagt.orchestrator.surface.agent;

import static dev.jagt.orchestrator.surface.agent.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.protocol.ToolCall;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

class AgentToolGateControllerPushTest {

  private final ToolGateWorldModel world = ToolGateWorldModel.create();

  @Test
  void refusesPushToAnotherBranchInTheShapeTheModelReads() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));

    Map<String, Object> answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Bash", "git push origin dev", null),
                new MockHttpServletRequest())
            .getBody();

    assertThat(answered).extractingByKey("denied").asString().contains("ABC-1");
  }

  @Test
  void countsRefusedLineOnItsTask() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(
            Optional.of(
                Map.entry(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
                        .standing(sb -> sb.lastActiveAt(100_000))
                        .build())));

    world
        .controller()
        .gate(
            "/wt/ABC-1-proj",
            new ToolCall("Bash", "git push origin dev", null),
            new MockHttpServletRequest());

    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write = ArgumentCaptor.captor();
    verify(world.stateService()).reduce(eq("ABC-1"), write.capture());
    assertThat(
            write
                .getValue()
                .apply(
                    world.reducer(),
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
                .gate()
                .refusals())
        .containsExactly(Map.entry(RefusalKind.SESSION_LINE, 1));
  }

  @Test
  void answersPushOfTheTasksOwnBranchWithNothing() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));

    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Bash", "git push origin ABC-1", null),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void refusesNothingFromDirectoryNoTaskOwns() {
    when(world.stateService().findByWorktree("/elsewhere")).thenReturn(Optional.empty());

    var answered =
        world
            .controller()
            .gate(
                "/elsewhere",
                new ToolCall("Bash", "git push origin dev", null),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void answersNothingForToolThatCannotPush() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));

    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Read", "git push origin dev", null),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void answersCallWithNoPayloadWithNothing() {
    var answered = world.controller().gate("/wt/ABC-1-proj", null, new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void namesTheProjectsOwnRemoteInTheHintOfRefusedPush() {
    when(world.configService().project("proj"))
        .thenReturn(projectConfig().withBase("upstream/main").withRemote("upstream").build());
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));

    Map<String, Object> answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Bash", "git push --no-verify upstream ABC-1", null),
                new MockHttpServletRequest())
            .getBody();

    assertThat(answered).extractingByKey("denied").asString().contains("`git push upstream ABC-1`");
  }

  @Test
  void namesOriginInTheHintWhereTheTasksProjectIsNoLongerConfigured() {
    when(world.configService().project("proj"))
        .thenThrow(new IllegalArgumentException("Unknown project 'proj'"));
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));

    Map<String, Object> answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Bash", "git push --no-verify origin ABC-1", null),
                new MockHttpServletRequest())
            .getBody();

    assertThat(answered).extractingByKey("denied").asString().contains("`git push origin ABC-1`");
  }
}
