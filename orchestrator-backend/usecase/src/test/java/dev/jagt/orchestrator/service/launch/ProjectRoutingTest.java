package dev.jagt.orchestrator.service.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.launch.routing.RoutingMemory;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ProjectRoutingTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final FinishedTasks finished = mock(FinishedTasks.class);
  private final ArgumentCaptor<RoutingQuestion> asked = ArgumentCaptor.captor();
  private ProjectRouting routing;
  private FinishedTask quoteImportByApi;
  private FinishedTask guessedByRouter;

  @BeforeEach
  void setUp() {
    routing = new ProjectRouting(configService, assistants, finished, mock(RoutingMemory.class));
    quoteImportByApi =
        FinishedTask.of(
            "ABC-1",
            TaskStateBuilder.of("api", "/wt", TaskStatus.DONE)
                .standing(sb ->
                    sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.BOARD))))
                .ticket(tb -> tb.title("Quote import"))
                .build(),
            2L);
    guessedByRouter =
        FinishedTask.of(
            "ABC-2",
            TaskStateBuilder.of("web", "/wt", TaskStatus.DONE)
                .standing(sb ->
                    sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.TRACKER))))
                .ticket(tb -> tb.title("Guessed one"))
                .build(),
            2L);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api", new ProjectConfig("/api", "origin/main", "dev", List.of("backend")),
                        "web",
                            new ProjectConfig("/web", "origin/main", "dev", List.of("frontend")))));
    when(finished.all()).thenReturn(List.of());
    when(assistants.routing().routeProject(any(), any()))
        .thenReturn(new Answer<>(Optional.of(new RoutingAnswer("api", "")), TokenUsage.NONE));
  }

  @Test
  void matchesTheProjectWhoseLabelIsAmongTheTicketLabels() {
    TicketFacts facts =
        TicketFacts.defaults()
            .withExists(true)
            .withKey("ABC-1")
            .withTitle("Some ticket title")
            .withTrackerProject("ABC")
            .withLabels(List.of("area-x", "no-test", "backend"));

    List<String> matches =
        ProjectRouting.projectsMatching(
            facts, Map.of("group-a", List.of("backend"), "group-b", List.of("frontend")));

    assertThat(matches).containsExactly("group-a");
  }

  @Test
  void buysNoRoutingCallWhenThereIsNothingToChooseBetween() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/api", "origin/main", "dev", List.of()))));

    assertThat(routing.projectFor(TicketFacts.defaults().withKey("ABC-42")))
        .isEqualTo(new ProjectRouting.Placed(List.of("api")));
    verify(assistants.routing(), never()).routeProject(any(), any());
  }

  @Test
  void placesAnItemWhoseLabelsNameOneRepositoryWithoutAskingTheRouter() {
    TicketFacts item = TicketFacts.defaults().withKey("ABC-42").withLabels(List.of("backend"));

    assertThat(routing.projectFor(item)).isEqualTo(new ProjectRouting.Placed(List.of("api")));
    verify(assistants.routing(), never()).routeProject(any(), any());
  }

  @Test
  void placesAnItemInEveryRepositoryItsLabelsNameWithoutAskingTheRouter() {
    TicketFacts item =
        TicketFacts.defaults().withKey("ABC-42").withLabels(List.of("backend", "frontend"));

    assertThat(routing.projectFor(item).projects()).containsExactlyInAnyOrder("api", "web");
    verify(assistants.routing(), never()).routeProject(any(), any());
  }

  @Test
  void showsTheRouterOnlyThePlacementsSomethingConfirmed() {
    when(finished.all()).thenReturn(List.of(quoteImportByApi, guessedByRouter));

    routing.projectFor(TicketFacts.defaults().withKey("ABC-42"));

    verify(assistants.routing()).routeProject(asked.capture(), any());
    assertThat(asked.getValue().precedents()).containsExactly("- ABC-1 \"Quote import\" → api");
  }

  @Test
  void tellsTheRouterWhatEachRepositoryIs() {

    routing.projectFor(TicketFacts.defaults().withKey("ABC-42"));

    verify(assistants.routing()).routeProject(asked.capture(), any());
    assertThat(asked.getValue().projects())
        .containsOnly(Map.entry("api", "/api"), Map.entry("web", "/web"));
  }

  @Test
  void cutsTheDescriptionOfRepositoryPast300CharactersAndCountsWhatItCut() {
    ProjectConfig wordy =
        new ProjectConfig(
            new ProjectConfig.Repository(
                "/api", List.of(), "x".repeat(400), List.of(), List.of(), null, null, null),
            new ProjectConfig.Branches("origin/main", "dev", null, Map.of()),
            ProjectConfig.CodeHost.defaults(),
            new ProjectConfig.Verify(List.of(), null, List.of()),
            ProjectConfig.Setup.NONE);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api",
                        wordy,
                        "web",
                        new ProjectConfig("/web", "origin/main", "dev", List.of("frontend")))));

    routing.projectFor(TicketFacts.defaults().withKey("ABC-42"));

    verify(assistants.routing()).routeProject(asked.capture(), any());
    assertThat(asked.getValue().projects())
        .containsEntry("api", "x".repeat(300) + "… 100 more characters")
        .containsEntry("web", "/web");
  }

  @Test
  void leavesTheItemForHumanWhenTheRouterNamedRepositoryJagtDoesNotHave() {
    when(assistants.routing().routeProject(any(), any()))
        .thenReturn(new Answer<>(Optional.of(new RoutingAnswer("mobile", "")), TokenUsage.NONE));

    assertThat(routing.projectFor(TicketFacts.defaults().withKey("ABC-42")))
        .isInstanceOf(ProjectRouting.Undecided.class);
  }

  @Test
  void reportsRouterThatAnsweredNothingAsUnreadableRatherThanUndecided() {
    when(assistants.routing().routeProject(any(), any())).thenReturn(Answer.unavailable());

    assertThat(routing.projectFor(TicketFacts.defaults().withKey("ABC-42")))
        .isInstanceOf(ProjectRouting.Unreadable.class);
  }
}
