package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ShipConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JagtDeliveriesVerificationTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final BranchPublication publication = mock(BranchPublication.class);
  private final CodeHost host = mock(CodeHost.class);

  @TempDir private Path root;

  private StateService state;
  private JagtDeliveries deliveries;

  @BeforeEach
  void projectShipsByJagtAndOwesVerificationRun() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        projectConfig()
                            .withCodeHost("github")
                            .withShip(new ShipConfig("jagt", null))
                            .withVerifyCommand(List.of("make", "check"))
                            .build())));
    state = stateService().withRoot(root).build();
    deliveries =
        new JagtDeliveries(
            state,
            new PushClearance(
                new ShipModes(configService),
                configService,
                new ReportRules(new TaskChart(Composition.builtIn()))),
            publication,
            host,
            mock(RequestTexts.class));
    when(publication.carries(any(), any())).thenReturn(true);
    when(publication.publish(anyString(), anyString(), anyString())).thenReturn("git@host:a/b.git");
    when(host.openRequest(anyString(), anyString(), any()))
        .thenReturn(new Answer<>(Optional.of("https://host/mr/7"), TokenUsage.NONE));
  }

  @Test
  @Tag("scenario:task-flow/a-verification-run")
  void pushesNothingWhileTheReportFromWorkOwesVerificationRun() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    AgentStatusMessage delivered = deliveries.delivered(said, "ABC-42");

    assertThat(delivered.request().reviewRequests()).isEmpty();
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void pushesOnceTheShipFollowsPassedRun() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build());
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    AgentStatusMessage delivered = deliveries.delivered(said, "ABC-42");

    assertThat(delivered.request().reviewRequests())
        .containsExactly(Map.entry("proj", "https://host/mr/7"));
  }
}
