package dev.jagt.orchestrator.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.VisualizeConfig;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessageContextsTest {

  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  private StateService state;
  private MessageContexts contexts;

  @BeforeEach
  void wireContexts() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    contexts = new MessageContexts(state, configService);
  }

  @Test
  void owesJudgementOnEverySwitchThatIsOnToSessionStillInNew() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    ConfigFile.AgentConfig.defaults().withVisualize(new VisualizeConfig(true))));

    MessageContext context = contexts.sessionContextFor("ABC-1");
    assertThat(context.switchesOn()).containsExactly("visualize");
    assertThat(context.firstReport()).isTrue();
  }

  @Test
  void knowsNoSwitchIsOnWhenNoneIs() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThat(contexts.sessionContextFor("ABC-1").switchesOn()).isEmpty();
  }

  @Test
  void marksTheFirstReportOnlyWhileTheTaskIsNew() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    ConfigFile.AgentConfig.defaults().withVisualize(new VisualizeConfig(true))));

    assertThat(contexts.sessionContextFor("ABC-1").firstReport()).isFalse();
  }

  @Test
  void missesThePictureWhileTheWorktreeHoldsNoTaskVisual() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThat(contexts.sessionContextFor("ABC-1").visualMissing()).isTrue();
  }

  @Test
  void missesNoPictureOnceTheWorktreeHoldsTheTaskVisual() throws IOException {
    Files.writeString(root.resolve("task_visual.md"), "picture");
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThat(contexts.sessionContextFor("ABC-1").visualMissing()).isFalse();
  }

  @Test
  void missesNoPictureOfTaskWithoutWorktree() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "", TaskStatus.IN_PROGRESS).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThat(contexts.sessionContextFor("ABC-1").visualMissing()).isFalse();
  }
}
