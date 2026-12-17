package dev.jagt.orchestrator.command.stats;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class UsageStatsRendererSessionsTest {

  private static final long NOW = 1_000_000_000L;

  @TempDir private Path root;
  private UsageStatsWorldModel world;

  @BeforeEach
  void openWorld() {
    world = UsageStatsWorldModel.of(root, NOW);
  }

  @Test
  void showsWhichKindOfCallTheSpendWentOnBiggestFirst() {
    world.tracker().record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(25_000, 0, 170, 0.05));
    world
        .tracker()
        .record(AssistantCallKind.REVIEW_SWEEP, TokenUsage.ofCall(900_000, 0, 5_000, 1.80));
    String out = world.renderer().render(world.state().tasks());

    assertThat(out).contains("BY CALL");
    assertThat(out.indexOf("review sweep")).isLessThan(out.indexOf("ticket read"));
    assertThat(out).doesNotContain("merge-request read");
  }

  @Test
  void ranksTheTasksByWhatTheyConsumed() {
    world.state().putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.CI_POLLING).build());
    world
        .state()
        .putTask(
            "ABC-2",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .ticket(tb -> tb.alias("a2"))
                .build());
    world.tracker().record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(25_000, 0, 100, 0.05));
    world.tracker().chargeTask("ABC-1", TokenUsage.ofCall(25_000, 0, 100, 0.05));
    world
        .tracker()
        .record(AssistantCallKind.REVIEW_SWEEP, TokenUsage.ofCall(900_000, 0, 5_000, 1.80));
    world.tracker().chargeTask("ABC-2", TokenUsage.ofCall(900_000, 0, 5_000, 1.80));
    String out = world.renderer().render(world.state().tasks());

    assertThat(out.indexOf("ABC-2")).isLessThan(out.indexOf("ABC-1"));
    assertThat(out).contains("average per call");
  }

  @Test
  void keepsRetiredTasksSpendInTheSessionTotal() {
    world.state().putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.CI_POLLING).build());
    world
        .tracker()
        .record(AssistantCallKind.REVIEW_SWEEP, TokenUsage.ofCall(500_000, 0, 1_000, 1.0));
    world.tracker().chargeTask("ABC-1", TokenUsage.ofCall(500_000, 0, 1_000, 1.0));
    world.state().removeTask("ABC-1");
    String out = world.renderer().render(world.state().tasks());

    assertThat(out).contains("(nothing spent on the current tasks)");
    assertThat(out.lines().filter(l -> l.startsWith("this session")).findFirst().orElseThrow())
        .contains("501k");
  }

  @Test
  void showsNothingSpentBeforeTheFirstCall() {
    world.state().putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());
    String out = world.renderer().render(world.state().tasks());

    assertThat(out).contains("(nothing spent on the current tasks)");
    assertThat(out).doesNotContain("average per call");
  }

  @ParameterizedTest
  @EnumSource(AssistantCallKind.class)
  void keepsEveryCallKindLabelInsideItsColumn(AssistantCallKind kind) {
    assertThat(kind.label().length()).isLessThanOrEqualTo(UsageStatsRenderer.LABEL_W);
  }

  @Test
  void showsColdStartsPerKindAndQuestionMarkWhereNoCacheFieldWasRead() {
    world
        .tracker()
        .record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(25_000, 0, 170, 0.05).asStart());
    world
        .tracker()
        .record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(900, 24_000, 170, 0.02).asStart());
    world
        .tracker()
        .record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(900, 24_000, 170, 0.02).asStart());
    world
        .tracker()
        .record(AssistantCallKind.REVIEW_SWEEP, TokenUsage.ofCall(900_000, 0, 5_000, 1.80));
    String out = world.renderer().render(world.state().tasks());

    assertThat(out.lines().filter(l -> l.startsWith("ticket read")).findFirst().orElseThrow())
        .endsWith("1/3");
    assertThat(out.lines().filter(l -> l.startsWith("review sweep")).findFirst().orElseThrow())
        .endsWith("?");
  }

  @Test
  void listsTheAgentSessionsBiggestFirstAndTotalsThem() {
    world
        .state()
        .putTask(
            "ABC-1",
            aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS)
                .build()
                .withGate(g ->
                    g.withAgentSpend(
                        new AgentSpend(TokenUsage.ofCall(25_000, 0, 100, 0.05), Map.of()))));
    world
        .state()
        .putTask(
            "ABC-2",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.alias("a2"))
                .build()
                .withGate(g ->
                    g.withAgentSpend(
                        new AgentSpend(TokenUsage.ofCall(900_000, 0, 5_000, 1.80), Map.of()))));
    world
        .state()
        .putTask(
            "ABC-3",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.alias("a3"))
                .build());
    String out = world.renderer().render(world.state().tasks());

    assertThat(out).contains("AGENT SESSION", "agents");
    assertThat(out.indexOf("ABC-2")).isLessThan(out.indexOf("ABC-1"));
    assertThat(out).doesNotContain("ABC-3");
  }

  @Test
  void showsNoAgentSessionsWhereNoAgentSpentAnything() {
    world.state().putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    String out = world.renderer().render(world.state().tasks());

    assertThat(out).doesNotContain("AGENT SESSION");
  }

  @Test
  void averagesTheSessionsTokensOverItsCalls() {
    world.tracker().record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(4_000, 0, 1_000, 0.05));
    world
        .tracker()
        .record(AssistantCallKind.REVIEW_SWEEP, TokenUsage.ofCall(4_000, 0, 1_000, 0.05));
    String out = world.renderer().render(world.state().tasks());

    assertThat(out).contains("average per call: 5.0k tokens");
  }
}
