package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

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
class GitLabCliRequestLabelsTest {

  private final Processes processes = mock(Processes.class);
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();
  private final GitLabCli gitlab = new GitLabCli(processes, new ReachLedger(), FakeHost.machine());

  static Stream<Arguments> draftsAndTheCommandsTheyEndIn() {
    return Stream.of(
        Arguments.of(
            new RequestDraft("b", "main", "title", "body", List.of("origin:agent", "size:s")),
            new String[] {"-f", "description=body", "-f", "labels=origin:agent,size:s"}),
        Arguments.of(
            new RequestDraft("b", "main", "title", "body"),
            new String[] {"-f", "title=title", "-f", "description=body"}));
  }

  @ParameterizedTest
  @MethodSource("draftsAndTheCommandsTheyEndIn")
  void requestIsCreatedWithTheLabelsOfTheDraftAsOneField(RequestDraft draft, String... ending) {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(
            new Processes.Result(
                0,
                "{\"web_url\":\"https://git.example.invalid/shop/web/-/merge_requests/8\"}",
                ""));

    gitlab.requests().openRequest(host, "git@git.example.invalid:shop/web.git", draft);

    ArgumentCaptor<List<String>> created = ArgumentCaptor.captor();
    verify(processes, times(2)).run(isNull(), any(Duration.class), created.capture());
    assertThat(created.getAllValues().get(1)).endsWith(ending);
  }

  @Test
  void labelsAreAddedToTheRequestByItsNumberInTheRepositoryItLivesIn() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "", ""));

    gitlab
        .requests()
        .labelRequest(
            host,
            "https://git.example.invalid:8443/shop/web/-/merge_requests/7",
            List.of("merged:clean", "ai"));

    ArgumentCaptor<List<String>> updated = ArgumentCaptor.captor();
    verify(processes).run(isNull(), any(Duration.class), updated.capture());
    assertThat(updated.getValue())
        .containsSubsequence(
            "mr",
            "update",
            "7",
            "--label",
            "merged:clean,ai",
            "-R",
            "git.example.invalid:8443/shop/web");
  }
}
