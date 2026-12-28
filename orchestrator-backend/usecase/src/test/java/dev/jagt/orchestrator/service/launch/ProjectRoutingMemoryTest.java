package dev.jagt.orchestrator.service.launch;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.launch.routing.RoutingMemory;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RulePair;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectRoutingMemoryTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final FinishedTasks finished = mock(FinishedTasks.class);
  @TempDir private Path root;
  private RoutingMemory memory;
  private ProjectRouting routing;

  @BeforeEach
  void setUp() {
    memory =
        new RoutingMemory(orchestratorPaths().withRoot(root).build().layout(), new FakeClock());
    routing = new ProjectRouting(configService, assistants, finished, memory);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                        "web", new ProjectConfig("/web", "origin/main", "dev", List.of()))));
  }

  @Test
  void writesDownWhatPlacedAnItemNoLabelCouldPlace() {
    when(assistants.routing().routeProject(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new RoutingAnswer("api", "ABC items about quote import")),
                TokenUsage.NONE));

    routing.projectFor(TicketFacts.defaults().withKey("ABC-42"));

    assertThat(memory.rules()).containsExactly("ABC items about quote import -> api");
  }

  @Test
  void mergesTheWordingsOneRuleWasWrittenInOnceTheMemoryIsFull() throws IOException {
    when(assistants.routing().routeProject(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new RoutingAnswer("api", "importing quotes")), TokenUsage.NONE));
    Files.createDirectories(root.resolve("memory"));
    Files.writeString(
        root.resolve("memory/routing.md"),
        "quote import -> api\n"
            + IntStream.rangeClosed(1, 58)
                .mapToObj(n -> "used rule " + n + " -> web #1\n")
                .collect(Collectors.joining()));
    when(assistants.routing().sameRules(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new RulePair("quote import -> api", "importing quotes -> api")),
                TokenUsage.NONE));

    routing.projectFor(TicketFacts.defaults().withKey("ABC-42"));

    assertThat(memory.rules())
        .contains("quote import -> api")
        .doesNotContain("importing quotes -> api");
  }
}
