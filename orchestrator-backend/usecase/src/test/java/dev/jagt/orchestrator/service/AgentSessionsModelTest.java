package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentSessionsModelTest {

  @TempDir private Path root;

  private StateService state;
  private AgentSessions sessions;
  private TaskState reviewPending;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresAgentSessionsOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    sessions = wired.sessions();
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
  }

  @Test
  void startsTheFreshSessionOnTheModelTheNotesName() throws Exception {
    Files.writeString(root.resolve("task_notes.md"), "kept the retry\nnext-model: sonnet\n");
    state.putTask("ABC-1", reviewPending);

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow(
            "jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, new Rung("", "sonnet", ""));
  }

  @Test
  void startsTheFreshSessionOnTheFirstRungWhenTheNotesNameNoModel() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects: {}
          agent:
            tiers:
              - {cli: claude, model: sonnet, effort: medium}
              - {cli: claude, model: opus, effort: high}
        """);
    state.putTask("ABC-1", reviewPending);

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "sonnet", "medium"));
  }

  @Test
  void startsChoreOnTheRungRoutesNames() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects: {}
          agent:
            tiers:
              - {cli: claude, model: sonnet, effort: medium}
              - {cli: claude, model: opus, effort: high}
            routes: {chore: 2}
        """);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .ticket(ticket -> ticket.trackerType("chore"))
            .build());

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "opus", "high"));
  }

  @Test
  void startsTypeRoutesDoNotMapOnTheFirstRung() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects: {}
          agent:
            tiers:
              - {cli: claude, model: sonnet, effort: medium}
              - {cli: claude, model: opus, effort: high}
            routes: {chore: 2}
        """);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .ticket(ticket -> ticket.trackerType("bug"))
            .build());

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "sonnet", "medium"));
  }

  @Test
  void startsTheFreshSessionOnTheNotesModelOverTheConfiguredOne() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects: {}
          agent:
            tiers:
              - {cli: claude, model: sonnet, effort: medium}
              - {cli: claude, model: opus, effort: high}
        """);
    Files.writeString(root.resolve("task_notes.md"), "next-model: opus\n");
    state.putTask("ABC-1", reviewPending);

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "opus", "high"));
  }

  @Test
  void startsTheNextSessionBackOnTheConfiguredModelAfterTierUp() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects: {}
          agent:
            tiers:
              - {cli: claude, model: sonnet, effort: medium}
              - {cli: claude, model: opus, effort: high}
        """);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 1))));
    when(host.runtime().models()).thenReturn(List.of("opus", "sonnet"));
    when(host.runtime().displayName()).thenReturn("Claude");

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "sonnet", "medium"));
    assertThat(
            java.util.Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier())
                .raised())
        .isFalse();
  }

  @Test
  void recordsTheDefaultLadderOnStartedSessionAboveItsOwnModel() {
    state.putTask("ABC-1", reviewPending);
    when(host.runtime().models()).thenReturn(List.of("opus", "sonnet"));
    when(host.runtime().tiers())
        .thenReturn(
            List.of(new Rung("claude", "sonnet", "medium"), new Rung("claude", "opus", "high")));
    when(host.runtime().displayName()).thenReturn("Claude");

    sessions.openTaskTab("ABC-1", "auto");

    assertThat(
            java.util.Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier())
                .rungs())
        .containsExactly("sonnet at medium", "opus at high");
  }

  @Test
  void startsTheFreshSessionOnTheCliDefaultWhenNeitherNotesNorConfigNameModel() {
    state.putTask("ABC-1", reviewPending);

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void startsTheFreshSessionOnTheDefaultModelWhenTheRuntimeCannotChoose() throws Exception {
    Files.writeString(root.resolve("task_notes.md"), "next-model: sonnet\n");
    state.putTask("ABC-1", reviewPending);
    when(host.runtime().models()).thenReturn(List.of());
    when(host.runtime().displayName()).thenReturn("Codex");

    sessions.openTaskTab("ABC-1", "auto");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }
}
