package dev.jagt.orchestrator.adapter.codehost;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.GitLabCli;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class ChosenCodeHostGitlabTest {

  private static final String REMOTE = "https://git.example.invalid/shop/web.git";

  private final ConfigService configService = mock(ConfigService.class);
  private final Processes processes = mock(Processes.class);
  private final ArgumentCaptor<List<String>> command = ArgumentCaptor.captor();
  private final ChosenCodeHost host =
      new ChosenCodeHost(
          configService, List.of(new GitLabCli(processes, new ReachLedger(), FakeHost.machine())));

  @BeforeEach
  void chooseGitlab() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("gitlab").build())));
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""));
  }

  @Test
  void branchIsReadThroughTheDriverTheKeyChooses() {
    var reading = host.onBranchSince("shop", REMOTE, "dev", "0123abc");

    verify(processes).run(any(), any(Duration.class), command.capture());
    assertThat(Path.of(command.getValue().getFirst()).getFileName()).hasToString("glab");
    assertThat(reading).isEqualTo(new Reading.Read<>(new CommitPipeline("none", "")));
  }

  @ParameterizedTest
  @CsvSource({
    "https://git.example.invalid/shop/web.git",
    "https://github.corp.invalid/shop/web.git"
  })
  void commitIsReadThroughGlabWhateverTheHostIsNamedWhereTheKeyChoosesIt(String remote) {
    host.onCommit("shop", remote, "0123abc");

    verify(processes).run(any(), any(Duration.class), command.capture());
    assertThat(Path.of(command.getValue().getFirst()).getFileName()).hasToString("glab");
  }

  @Test
  void requestIsOpenedThroughTheDriverTheKeyChooses() {
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"web_url\":\"https://git.example.invalid/shop/web/-/merge_requests/7\"}]",
                ""));

    var answer = host.openRequest("shop", REMOTE, new RequestDraft("b", "main", "t", "d"));

    verify(processes).run(any(), any(Duration.class), command.capture());
    assertThat(Path.of(command.getValue().getFirst()).getFileName()).hasToString("glab");
    assertThat(answer.facts()).contains("https://git.example.invalid/shop/web/-/merge_requests/7");
  }

  @Test
  void openRequestIsLookedUpThroughTheDriverTheKeyChooses() {
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"web_url\":\"https://git.example.invalid/shop/web/-/merge_requests/7\"}]",
                ""));

    var reading = host.openRequestOf("shop", REMOTE, "b");

    verify(processes).run(any(), any(Duration.class), command.capture());
    assertThat(Path.of(command.getValue().getFirst()).getFileName()).hasToString("glab");
    assertThat(reading)
        .isEqualTo(new Reading.Read<>("https://git.example.invalid/shop/web/-/merge_requests/7"));
  }

  @Test
  void requestIsClosedThroughTheDriverTheKeyChooses() {
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "", "Closed"));

    var answer =
        host.closeRequest(
            "shop", REMOTE, "https://git.example.invalid/shop/web/-/merge_requests/7");

    verify(processes).run(any(), any(Duration.class), command.capture());
    assertThat(Path.of(command.getValue().getFirst()).getFileName()).hasToString("glab");
    assertThat(answer.facts()).isPresent();
  }
}
