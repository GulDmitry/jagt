package dev.jagt.orchestrator.adapter.codehost;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.cli.github.GitHubCli;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.GitLabCli;
import dev.jagt.orchestrator.adapter.codehost.command.CommandPipeline;
import dev.jagt.orchestrator.adapter.codehost.offline.NoCodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class ChosenCodeHostTest {

  private static final String REMOTE = "https://git.example.invalid/shop/web.git";

  private final ConfigService configService = mock(ConfigService.class);
  private final Processes processes = mock(Processes.class);
  private final ArgumentCaptor<List<String>> command = ArgumentCaptor.captor();
  private final ReachLedger reach = new ReachLedger();
  private final ChosenCodeHost host =
      new ChosenCodeHost(
          configService,
          List.of(
              new GitHubCli(processes, reach, FakeHost.machine()),
              new GitLabCli(processes, reach, FakeHost.machine()),
              new CommandPipeline(processes, reach),
              new NoCodeHost()));

  @ParameterizedTest
  @CsvSource(
      nullValues = "NONE",
      value = {"NONE, NONE, gh", "gitlab, NONE, glab", "gitlab, github, gh"})
  void theDriverIsChosenByTheProjectsKeyThenTheOrchestratorsThenGitHub(
      String orchestratorKey, String projectKey, String program) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withCodeHost(orchestratorKey)
                .withProjects(Map.of("shop", shopProject().withKind(projectKey).build())));
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""));

    host.onCommit("shop", REMOTE, "0123abc");

    verify(processes).run(any(), any(Duration.class), command.capture());
    assertThat(Path.of(command.getValue().getFirst()).getFileName()).hasToString(program);
  }

  @Test
  void projectChoosingCommandReadsTheStateItsCommandPrints() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject()
                            .withKind("command")
                            .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
                            .build())));
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "success", ""));

    var reading = host.onCommit("shop", REMOTE, "0123abc");

    assertThat(reading).isEqualTo(new Reading.Read<>(new CommitPipeline("success", "0123abc")));
  }

  @Test
  void projectChoosingNoneSettlesWithoutReadingAnything() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("none").build())));

    var reading = host.onCommit("shop", REMOTE, "0123abc");

    assertThat(reading).isEqualTo(new Reading.Read<>(CommitPipeline.unhosted()));
    verifyNoInteractions(processes);
  }

  @Test
  void kindNoDriverAnswersForIsUnreadAsFailed() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("bitbucket").build())));

    var reading = host.onCommit("shop", REMOTE, "0123abc");

    assertThat(reading).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  @Test
  void settlesDeployWithNoPipelineForProjectWithNoRemoteAndNoCodeHostKey() {
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("shop", shopProject().build())));

    var reading = host.onCommit("shop", "", "0123abc");

    assertThat(reading).isEqualTo(new Reading.Read<>(CommitPipeline.unhosted()));
  }

  @Test
  void noRequestIsClosedWhereTheRemoteIsLocalPath() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("github").build())));

    var answer =
        host.closeRequest(
            "shop", "/srv/repos/web", "https://github.example.invalid/other-org/other-repo/pull/9");

    assertThat(answer.failure()).isEqualTo(LinkRefusal.HOSTLESS_REMOTE.said());
    verifyNoInteractions(processes);
  }

  @Test
  void noRequestIsClosedOnHostOtherThanTheRemotesWhateverItsPath() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("github").build())));

    var answer = host.closeRequest("shop", REMOTE, "https://other.example.invalid/shop/web/pull/9");

    assertThat(answer.failure()).isEqualTo(LinkRefusal.OTHER_HOST.said());
    verifyNoInteractions(processes);
  }

  @Test
  void theNotesAreReadThroughTheDriverTheProjectChose() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("none").build())));

    var reading =
        host.openThreads("shop", "https://git.example.invalid/shop/web/-/merge_requests/7");

    assertThat(reading).isEqualTo(new Reading.Read<>(OpenThreads.NONE));
  }
}
