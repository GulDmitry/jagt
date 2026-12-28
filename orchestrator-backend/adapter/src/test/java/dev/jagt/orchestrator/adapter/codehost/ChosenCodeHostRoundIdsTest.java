package dev.jagt.orchestrator.adapter.codehost;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChosenCodeHostRoundIdsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final CodeHostDriver driver = mock(CodeHostDriver.class);
  private final RequestDriver requests = mock(RequestDriver.class);
  private final PipelineDriver pipelines = mock(PipelineDriver.class);
  private final ChosenCodeHost host = new ChosenCodeHost(configService, List.of(driver));

  @BeforeEach
  void chooseDriverReadingOneFailedJob() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("gitlab").build())));
    when(driver.kinds()).thenReturn(Set.of("gitlab"));
    when(driver.requests()).thenReturn(requests);
    when(driver.pipelines()).thenReturn(pipelines);
    when(requests.roundIds(any(), any()))
        .thenReturn(new RoundIds.Read(List.of(), Optional.of(new HostId("abc")), List.of()));
    when(pipelines.failedJobs(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(List.of(new FailedJob("77", "unit tests", "exit 1", false))),
                TokenUsage.NONE));
  }

  @Test
  void failingJobsAreTheirIdsNeverTheirWords() {
    RoundIds round =
        host.roundIds(
            "shop",
            "https://git.example.invalid/shop/web/-/merge_requests/7",
            "https://git.example.invalid/shop/web/-/pipelines/5");

    assertThat(((RoundIds.Read) round).failingJobs()).containsExactly(new HostId("77"));
  }

  @Test
  void roundIsUnparsedWhereOneFailedJobHasNoId() {
    when(pipelines.failedJobs(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    List.of(
                        new FailedJob("77", "unit tests", "exit 1", false),
                        new FailedJob("", "lint", "exit 1", false))),
                TokenUsage.NONE));

    RoundIds round =
        host.roundIds(
            "shop",
            "https://git.example.invalid/shop/web/-/merge_requests/7",
            "https://git.example.invalid/shop/web/-/pipelines/5");

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.UNPARSED));
  }

  @Test
  void roundIsUnreadWhereTheFailedJobsCannotBeRead() {
    when(pipelines.failedJobs(any(), any())).thenReturn(Answer.unavailable());

    RoundIds round =
        host.roundIds(
            "shop",
            "https://git.example.invalid/shop/web/-/merge_requests/7",
            "https://git.example.invalid/shop/web/-/pipelines/5");

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.FAILED));
  }
}
