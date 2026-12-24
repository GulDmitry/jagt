package dev.jagt.orchestrator.adapter.codehost.notes;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.time.Duration;
import java.util.List;
import java.util.Map;

class ChosenRequestNotesLiveContractTest extends ChosenRequestNotesContractTest {

  private static final String AWAITING =
      "[{\"url\":\""
          + REQUEST
          + "\",\"title\":\"Add a thing\",\"author\":\"ada\","
          + "\"headSha\":\"abc1\"}]";
  private static final String CHANGE =
      "{\"title\":\"Add a thing\",\"description\":\"It adds a thing.\",\"baseBranch\":\"main\","
          + "\"headSha\":\"abc1\",\"diff\":\"+a thing\",\"state\":\"open\"}";
  private static final String NOTES =
      "[{\"id\":\"n1\",\"author\":\"ada\",\"body\":\"Null here\"},"
          + "{\"id\":\"n2\",\"author\":\"grace\",\"body\":\"Fixed, thanks\"}]";

  private final RequestNotes notes;

  ChosenRequestNotesLiveContractTest() {
    super();
    ProjectConfig shop =
        shopProject()
            .withKind("command")
            .withReview(
                new ProjectConfig.Review(
                    List.of("/bin/awaiting", "{remote}"),
                    List.of("/bin/change", "{request}"),
                    List.of("/bin/post", "{request}", "{replyTo}"),
                    List.of()))
            .build();
    ProjectConfig.CodeHost host = shop.host();
    ProjectConfig configured =
        new ProjectConfig(
            shop.repository(),
            shop.branches(),
            new ProjectConfig.CodeHost(
                host.kind(),
                host.naming(),
                host.pipelineCommand(),
                host.retryCommand(),
                host.loginCommand(),
                host.writes(),
                List.of("/bin/notes", "{request}"),
                host.review()),
            shop.verify(),
            shop.setup());
    ConfigService configService = mock(ConfigService.class);
    Processes processes = mock(Processes.class);
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of(PROJECT, configured)));
    doReturn(new Processes.Result(1, "", "no such request"))
        .when(processes)
        .run(any(), any(Duration.class), anyList());
    doReturn(new Processes.Result(0, "[]", ""))
        .when(processes)
        .run(any(), any(Duration.class), argThat(command -> command.contains(QUIET_REMOTE)));
    doReturn(new Processes.Result(0, AWAITING, ""))
        .when(processes)
        .run(any(), any(Duration.class), argThat(command -> command.contains(REMOTE)));
    doReturn(new Processes.Result(0, CHANGE, ""))
        .when(processes)
        .run(
            any(),
            any(Duration.class),
            argThat(command -> command.getFirst().endsWith("change") && command.contains(REQUEST)));
    doReturn(new Processes.Result(0, NOTES, ""))
        .when(processes)
        .run(
            any(),
            any(Duration.class),
            argThat(command -> command.getFirst().endsWith("notes") && command.contains(REQUEST)));
    doReturn(new Processes.Result(0, "77\n", ""))
        .when(processes)
        .run(
            any(),
            any(Duration.class),
            argThat(command -> command.getFirst().endsWith("post") && command.contains(REQUEST)));
    notes =
        new ChosenRequestNotes(
            configService,
            List.of(new CommandNotes(processes, new ReachLedger())),
            new UnlistedBots(configService));
  }

  @Override
  RequestNotes notes() {
    return notes;
  }
}
