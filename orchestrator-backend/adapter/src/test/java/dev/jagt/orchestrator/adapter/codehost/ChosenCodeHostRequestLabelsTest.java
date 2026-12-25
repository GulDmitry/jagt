package dev.jagt.orchestrator.adapter.codehost;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.cli.github.GitHubCli;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.RequestLabels;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChosenCodeHostRequestLabelsTest {

  private static final String REMOTE = "https://git.example.invalid/shop/web.git";

  private final ConfigService configService = mock(ConfigService.class);
  private final Processes processes = mock(Processes.class);
  private final ArgumentCaptor<List<String>> command = ArgumentCaptor.captor();
  private final ChosenCodeHost host =
      new ChosenCodeHost(
          configService, List.of(new GitHubCli(processes, new ReachLedger(), FakeHost.machine())));

  @Test
  @Tag("scenario:git/the-three-events")
  void requestJagtCreatesCarriesTheLabelsOfTheProjectsOpenedEvent() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        shopProject()
                            .withKind("github")
                            .withWrites(
                                new ProjectConfig.Writes(
                                    List.of(),
                                    new RequestLabels(
                                        Map.of(RequestLabels.OPENED, List.of("jagt")))))
                            .build())));
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(0, "https://git.example.invalid/shop/web/pull/8", ""));

    host.openRequest("shop", REMOTE, new RequestDraft("b", "main", "title", "body"));

    verify(processes, times(2)).run(any(), any(Duration.class), command.capture());
    assertThat(command.getAllValues().get(1))
        .containsSubsequence("pr", "create", "--label", "jagt");
  }
}
