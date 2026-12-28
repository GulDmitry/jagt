package dev.jagt.orchestrator.adapter.codehost;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.cli.github.GitHubCli;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Duration;
import java.util.List;
import java.util.Map;

class ChosenCodeHostLiveContractTest extends ChosenCodeHostContractTest {

  private static final String NO_THREADS =
      "{\"data\":{\"viewer\":{\"login\":\"me\"},\"repository\":{\"pullRequest\":{"
          + "\"reviewThreads\":{\"pageInfo\":{\"hasNextPage\":false,\"endCursor\":null},"
          + "\"nodes\":[]}}}}}";

  private final CodeHost host;

  ChosenCodeHostLiveContractTest() {
    super();
    ConfigService configService = mock(ConfigService.class);
    Processes processes = mock(Processes.class);
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of(PROJECT, shopProject().build())));
    doReturn(new Processes.Result(1, "", "no pull request found"))
        .when(processes)
        .run(isNull(), any(Duration.class), anyList());
    doReturn(new Processes.Result(0, "[]", ""))
        .when(processes)
        .run(isNull(), any(Duration.class), argThat(command -> command.contains("list")));
    doReturn(new Processes.Result(0, "[{\"url\":\"" + OPEN_URL + "\"}]", ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat(command -> command.contains("list") && command.contains(OPEN_BRANCH)));
    doReturn(new Processes.Result(0, "https://git.example.invalid/shop/web/pull/7\n", ""))
        .when(processes)
        .run(isNull(), any(Duration.class), argThat(command -> command.contains("create")));
    doReturn(new Processes.Result(0, NO_THREADS, ""))
        .when(processes)
        .run(isNull(), any(Duration.class), argThat(command -> command.contains("graphql")));
    doReturn(new Processes.Result(0, "Closed pull request", ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat(command -> command.contains("close") && command.contains(OPEN_URL)));
    host =
        new ChosenCodeHost(
            configService,
            List.of(new GitHubCli(processes, new ReachLedger(), FakeHost.machine())));
  }

  @Override
  CodeHost host() {
    return host;
  }
}
