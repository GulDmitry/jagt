package dev.jagt.orchestrator.adapter.codehost;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.command.CommandPipeline;
import dev.jagt.orchestrator.adapter.codehost.offline.NoCodeHost;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ChosenPipelinesReadsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final ChosenCodeHost host = new ChosenCodeHost(configService, List.of(new NoCodeHost()));

  @Test
  void readNoDriverAnswersForIsWarnedWithItsProject() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("bitbucket").build())));

    try (FakeLogCapture log = new FakeLogCapture(ChosenPipelines.class)) {
      host.onCommit("shop", "https://git.example.invalid/shop/web.git", "0123abc");

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getMessage()).isEqualTo("code host read failed");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("project=shop");
          });
    }
  }

  @Test
  @Tag("scenario:deploy-check/a-command-reads-one-commit")
  void branchReadByDriverOfOneCommitIsGoneAndNotWarned() {
    ChosenCodeHost commandHost =
        new ChosenCodeHost(
            configService, List.of(new CommandPipeline(mock(Processes.class), new ReachLedger())));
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

    try (FakeLogCapture log = new FakeLogCapture(ChosenPipelines.class)) {
      var reading =
          commandHost.onBranchSince(
              "shop", "https://git.example.invalid/shop/web.git", "dev", "0123abc");

      assertThat(reading).isEqualTo(new Reading.Gone<>());
      assertThat(log.events()).isEmpty();
    }
  }
}
