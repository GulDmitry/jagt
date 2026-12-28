package dev.jagt.orchestrator.adapter.codehost.cli.github;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

@Tag("scenario:git/the-three-events")
class GitHubCliRequestLabelsTest {

  private final Processes processes = mock(Processes.class);
  private final GitHubCli github = new GitHubCli(processes, new ReachLedger(), FakeHost.machine());
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();
  private final ArgumentCaptor<List<String>> command = ArgumentCaptor.captor();

  static Stream<Arguments> draftsAndTheCommandsTheyEndIn() {
    return Stream.of(
        Arguments.of(
            new RequestDraft("b", "main", "title", "body", List.of("origin:agent", "size:s")),
            new String[] {
              "-R",
              "github.example.invalid/shop/web",
              "--label",
              "origin:agent",
              "--label",
              "size:s"
            }),
        Arguments.of(
            new RequestDraft("b", "main", "title", "body"),
            new String[] {"--body", "body", "-R", "github.example.invalid/shop/web"}));
  }

  @ParameterizedTest
  @MethodSource("draftsAndTheCommandsTheyEndIn")
  void pullRequestIsCreatedWithOneLabelFlagForEachLabelOfTheDraft(
      RequestDraft draft, String... ending) {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(
            new Processes.Result(0, "https://github.example.invalid/shop/web/pull/8\n", ""));

    github.requests().openRequest(host, "git@github.example.invalid:shop/web.git", draft);

    verify(processes, times(2)).run(isNull(), any(Duration.class), command.capture());
    assertThat(command.getAllValues().get(1)).endsWith(ending);
  }

  @Test
  void labelsAreAddedToTheRequestByItsAddressOnTheHostItLivesOn() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "", ""));

    github
        .requests()
        .labelRequest(
            host, "https://ghe.corp.invalid/acme/shop/pull/7", List.of("stopped:ships", "ai"));

    verify(processes).run(isNull(), any(Duration.class), command.capture());
    assertThat(command.getValue())
        .containsSubsequence(
            "pr",
            "edit",
            "https://ghe.corp.invalid/acme/shop/pull/7",
            "--add-label",
            "stopped:ships,ai");
  }
}
