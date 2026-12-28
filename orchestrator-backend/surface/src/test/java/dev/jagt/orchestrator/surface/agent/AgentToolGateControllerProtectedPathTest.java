package dev.jagt.orchestrator.surface.agent;

import static dev.jagt.orchestrator.surface.agent.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.protocol.ToolCall;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

class AgentToolGateControllerProtectedPathTest {

  private final ToolGateWorldModel world = ToolGateWorldModel.create();

  @BeforeEach
  void theProjectProtectsItsCiFolderAndItsOwnersFile() {
    when(world.configService().project("proj"))
        .thenReturn(
            projectConfig().withProtectedPaths(List.of("ci/**", ".github/CODEOWNERS")).build());
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));
  }

  @ParameterizedTest
  @ValueSource(strings = {"Edit", "MultiEdit", "Write", "NotebookEdit"})
  void refusesEveryWriteToolOnProtectedPathNamingThePathAndTheKey(String tool) {
    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall(tool, null, "/wt/ABC-1-proj/ci/lint.yml"),
                new MockHttpServletRequest());

    assertThat(answered.getBody())
        .extractingByKey("denied")
        .asString()
        .contains("ci/lint.yml")
        .contains("orchestrator.projects.proj.protectedPaths");
  }

  @Test
  void refusesProtectedFileNamedWithoutFolderAndCountsTheRefusal() {
    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Write", null, "/wt/ABC-1-proj/.github/CODEOWNERS"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNotNull();
    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write = ArgumentCaptor.captor();
    verify(world.stateService(), times(2)).reduce(eq("ABC-1"), write.capture());
    var refusals =
        write
            .getAllValues()
            .getLast()
            .apply(
                world.reducer(), TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
            .gate()
            .refusals();
    assertThat(refusals).containsExactly(Map.entry(RefusalKind.PROTECTED_PATH, 1));
  }

  @Test
  void letsWriteThroughOnPathTheProjectDoesNotProtect() {
    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Edit", null, "/wt/ABC-1-proj/src/Foo.java"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void letsWriteThroughOnProtectedNameOutsideTheWorktree() {
    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Write", null, "/elsewhere/ci/lint.yml"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }
}
