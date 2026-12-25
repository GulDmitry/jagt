package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.SessionHostModel;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayTierTest {

  @TempDir private Path root;

  private StateService state;
  private SessionRelay relay;
  private TaskState inProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTheRelayOverAnEmptyState() throws Exception {
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
  }

  @Test
  void restartsStoppedSessionOnTheNextRungWithTheSameTaskNotes() throws Exception {
    Files.writeString(root.resolve("task_notes.md"), "- tried the cache\n");
    state.putTask(
        "ABC-1",
        inProgress.withWork(
            w -> w.withTier(new ModelTier(List.of("sonnet at medium", "sonnet at high"), 1))));
    when(host.runtime().tiers())
        .thenReturn(
            List.of(new Rung("claude", "sonnet", "medium"), new Rung("claude", "sonnet", "high")));

    String said = relay.restartOnTier("ABC-1");

    assertThat(said).isEqualTo("session of ABC-1 started again on sonnet at high");
    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "sonnet", "high"));
    assertThat(Files.readString(root.resolve("task_notes.md"))).isEqualTo("- tried the cache\n");
    assertThat(Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier()).current())
        .isEqualTo("sonnet at high");
  }

  @Test
  void restartsStoppedSessionInTheCliTheNextRungNamesFromTheSameTaskNotes() throws Exception {
    Files.writeString(root.resolve("task_notes.md"), "- tried the cache\n");
    state.putTask(
        "ABC-1",
        inProgress.withWork(
            w -> w.withTier(new ModelTier(List.of("sonnet at medium", "codex gpt"), 1))));
    when(host.runtime().tiers())
        .thenReturn(List.of(new Rung("claude", "sonnet", "medium"), new Rung("codex", "gpt", "")));

    String said = relay.restartOnTier("ABC-1");

    assertThat(said).isEqualTo("session of ABC-1 started again on codex gpt");
    verify(host.tasks())
        .openTaskWindow(
            "jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, new Rung("codex", "gpt", ""));
    assertThat(Files.readString(root.resolve("task_notes.md"))).isEqualTo("- tried the cache\n");
    assertThat(state.task("ABC-1").orElseThrow().work().session().cli()).isEqualTo("codex");
  }

  @Test
  void refusesToRestartOnTierForSessionWithNoLadder() {
    state.putTask("ABC-1", inProgress);

    assertThatThrownBy(() -> relay.restartOnTier("ABC-1")).isInstanceOf(Refusal.class);
  }
}
