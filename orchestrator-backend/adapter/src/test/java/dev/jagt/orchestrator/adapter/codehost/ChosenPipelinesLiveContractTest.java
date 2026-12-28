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
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Duration;
import java.util.List;
import java.util.Map;

class ChosenPipelinesLiveContractTest extends ChosenPipelinesContractTest {

  private final HostPipelines host;

  ChosenPipelinesLiveContractTest() {
    super();
    Processes processes = mock(Processes.class);
    doReturn(new Processes.Result(1, "", "no run found"))
        .when(processes)
        .run(isNull(), any(Duration.class), anyList());
    doReturn(new Processes.Result(0, "[]", ""))
        .when(processes)
        .run(isNull(), any(Duration.class), argThat(command -> command.contains("list")));
    ConfigService configService = mock(ConfigService.class);
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of(PROJECT, shopProject().build())));
    doReturn(
            new Processes.Result(
                0,
                "[{\"status\":\"completed\",\"conclusion\":\"failure\",\"url\":\""
                    + RUN_URL
                    + "\"}]",
                ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat(command -> command.contains("list") && command.contains(RED_SHA)));
    doReturn(
            new Processes.Result(
                0,
                "{\"conclusion\":\"failure\",\"jobs\":[{\"databaseId\":77,\"name\":\"build\","
                    + "\"conclusion\":\"failure\"}]}",
                ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat(command -> command.contains("view") && command.contains("9")));
    doReturn(new Processes.Result(0, "Requested rerun of run 9", ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat(command -> command.contains("rerun") && command.contains("9")));
    host =
        new ChosenCodeHost(
            configService,
            List.of(new GitHubCli(processes, new ReachLedger(), FakeHost.machine())));
  }

  @Override
  HostPipelines host() {
    return host;
  }
}
