package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.TaskLaunches;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TaskLauncherTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final TaskLaunches launches = mock(TaskLaunches.class);
  private final TaskLauncher launcher =
      new TaskLauncher(
          configService,
          launches,
          mock(TaskResume.class),
          mock(PendingStarts.class),
          mock(StartGate.class));

  private final ConfigFile groupA =
      ConfigFile.defaults()
          .withProjects(
              Map.of("group-a", new ProjectConfig("/p", "origin/main", "dev", List.of())));
  private final Answer<TicketFacts> read =
      new Answer<>(Optional.of(TicketFacts.defaults().withKey("ABC-42")), TokenUsage.NONE);

  @Nested
  class MultiProjectTasks {
    @Test
    void createsOneTaskAcrossEveryProjectNamedInTheSameTokenTheFirstHoldingTheSession() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of(
                          "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                          "web", new ProjectConfig("/web", "origin/main", "dev", List.of()))));
      LaunchRequest request = LaunchRequest.of("ABC-1").withProject("web,api").normalized();

      launcher.launch(request);

      verify(launches).ticket(request, List.of("web", "api"));
    }

    @Test
    void leavesAnItemNobodyNamedProjectForToTheRouter() {
      launcher.launch(LaunchRequest.of("ABC-42"));

      verify(launches).ticket(LaunchRequest.of("ABC-42"), null);
    }

    @Test
    void handsIntakesPaidReadOnWithTheProjectItPlacedTheItemIn() {
      when(configService.load()).thenReturn(groupA);
      LaunchRequest request = LaunchRequest.of("ABC-42").withProject("group-a");

      launcher.launch(request, read);

      verify(launches).ticket(request, List.of("group-a"), read);
    }

    @Test
    void refusesTheLaunchWhenOneOfTheNamedProjectsIsNotConfigured() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of("api", new ProjectConfig("/p", "origin/main", "dev", List.of()))));

      assertThatThrownBy(
              () -> launcher.launch(LaunchRequest.of("ABC-1").withProject("api,typo").normalized()))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("unknown project [typo]");

      verifyNoInteractions(launches);
    }

    @Test
    void skipsEmptyEntriesInListOfProjects() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of(
                          "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                          "web", new ProjectConfig("/web", "origin/main", "dev", List.of()))));

      assertThat(launcher.resolveProjects("api, ,web")).containsExactly("api", "web");
    }
  }

  @Nested
  class LaunchAnswers {
    @Test
    void answersWhatTheTicketLaunchAnsweredForRequestNamingTicket() {
      LaunchRequest request = LaunchRequest.of("ABC-42");
      when(launches.ticket(request, null)).thenReturn(Launched.created("ABC-42", "started"));

      assertThat(launcher.launch(request)).isEqualTo(Launched.created("ABC-42", "started"));
    }

    @Test
    void answersWhatTheWrittenLaunchAnsweredForRequestCarryingOnlyWords() {
      when(configService.load()).thenReturn(groupA);
      LaunchRequest request =
          LaunchRequest.defaults().withProject("group-a").withNotes("tighten the parser");
      when(launches.written(request, List.of("group-a")))
          .thenReturn(Launched.created("tighten-the-parser", "started"));

      assertThat(launcher.launch(request))
          .isEqualTo(Launched.created("tighten-the-parser", "started"));
    }

    @Test
    void answersWhatTheTicketLaunchAnsweredForAnItemIntakeAlreadyRead() {
      when(configService.load()).thenReturn(groupA);
      LaunchRequest request = LaunchRequest.of("ABC-42").withProject("group-a");
      when(launches.ticket(request, List.of("group-a"), read))
          .thenReturn(Launched.created("ABC-42", "started"));

      assertThat(launcher.launch(request, read)).isEqualTo(Launched.created("ABC-42", "started"));
    }

    @Test
    void answersWhatTheWrittenLaunchAnsweredForTypedLine() {
      when(configService.load()).thenReturn(groupA);
      when(launches.written(any(), eq(List.of("group-a"))))
          .thenReturn(Launched.created("tighten-the-parser", "started"));

      assertThat(launcher.launchLine("group-a tighten the parser"))
          .isEqualTo(Launched.created("tighten-the-parser", "started"));
    }
  }

  @Nested
  class ProjectChoicePlanFirst {
    @Test
    void placesWrittenWordsInTheOnlyConfiguredProjectWhenNoneIsNamed() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of("api", new ProjectConfig("/api", "origin/main", "dev", List.of()))));
      LaunchRequest request = LaunchRequest.defaults().withNotes("tidy the logs");

      launcher.launch(request);

      verify(launches).written(request, List.of("api"));
    }

    @Test
    void asksWhichProjectWhenWrittenWordsNameNoneAndSeveralAreConfigured() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of(
                          "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                          "web", new ProjectConfig("/web", "origin/main", "dev", List.of()))));

      assertThatThrownBy(() -> launcher.launch(LaunchRequest.defaults().withNotes("tidy the logs")))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("specify one");
    }

    @Test
    void refusesStartWithNoProjectThatIsNotPlanFirstAndCreatesNothing() {
      Launched refused = launcher.launchUnplaced(LaunchRequest.of("ABC-42"));

      assertThat(refused.created()).isFalse();
      verifyNoInteractions(launches);
    }

    @Test
    void startsPlanFirstRequestWithNoProjectWithoutResolvingProject() {
      LaunchRequest request = LaunchRequest.of("ABC-42").withMode("plan");
      when(launches.unplaced(request)).thenReturn(Launched.created("ABC-42", "initialized"));

      Launched started = launcher.launchUnplaced(request);

      assertThat(started.taskId()).isEqualTo("ABC-42");
      verifyNoInteractions(configService);
    }

    @Test
    void refusesPlanFirstStartNamingNeitherTicketNorNotes() {
      Launched refused = launcher.launchUnplaced(LaunchRequest.defaults().withMode("plan"));

      assertThat(refused.reason()).isEqualTo(Launched.Reason.NOTHING_TO_DO);
      verifyNoInteractions(launches);
    }
  }

  @Nested
  class TicketAndTaskRefusals {
    @Test
    void refusesWordsTypedAsTicketBeforeAnyReadIsPaidFor() {
      Launched refused = launcher.launch(LaunchRequest.of("widgets try the board"));

      assertThat(refused.created()).isFalse();
      assertThat(refused.message()).contains("a ticket is a key or a URL");
      verifyNoInteractions(launches);
    }

    @Test
    void makesTaskOfTypedLineThatOpensOnProjectAndNamesNoTicket() {
      when(configService.load()).thenReturn(groupA);

      launcher.launchLine("group-a tighten the parser");

      ArgumentCaptor<LaunchRequest> written = ArgumentCaptor.forClass(LaunchRequest.class);
      verify(launches).written(written.capture(), eq(List.of("group-a")));
      assertThat(written.getValue().notes()).isEqualTo("tighten the parser");
    }

    @Test
    void refusesTaskWithNeitherTicketNorAnythingToDo() {
      var refused = launcher.launch(LaunchRequest.defaults().withProject("group-a"));

      assertThat(refused.created()).isFalse();
      assertThat(refused.reason()).isEqualTo(Launched.Reason.NOTHING_TO_DO);
      verifyNoInteractions(launches);
    }
  }
}
