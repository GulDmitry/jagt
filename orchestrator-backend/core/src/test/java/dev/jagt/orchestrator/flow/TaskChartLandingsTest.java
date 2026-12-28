package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.statechart.Macrostep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TaskChartLandingsTest {

  private final TaskChart taskChart = new TaskChart(Composition.builtIn());

  @Test
  void startsAtNewOnChartTheEngineValidatedAsReachableAndLeavable() {
    assertThat(taskChart.chart().initial().toPlain())
        .containsExactly(
            entry("lifecycle", "NEW"),
            entry("stop", "NONE"),
            entry("plan", "OPEN"),
            entry("report", "PLAIN"),
            entry("turn", "CLOSED"),
            entry("deploy", "NONE"),
            entry("git", "UNREAD"),
            entry("repo", "NONE"),
            entry("request", "NONE"),
            entry("checks", "NONE"),
            entry("approval", "UNREAD"),
            entry("infra", "NONE"),
            entry("acceptance", "NONE"),
            entry("master", "STANDS_IN"),
            entry("session", "NONE"));
  }

  @Test
  void rendersTheDiagramTheDocsPageShows() throws IOException {
    String[] regions = taskChart.chart().render().split("    --\n", 0);

    assertThat(Files.readString(Path.of("../../docs/task-chart.md")))
        .isEqualTo("# The task lifecycle chart\n\n```mermaid\n" + regions[0] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-stop-chart.md")))
        .isEqualTo("# The task stop chart\n\n```mermaid\nstateDiagram-v2\n" + regions[1] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-plan-chart.md")))
        .isEqualTo("# The task plan chart\n\n```mermaid\nstateDiagram-v2\n" + regions[2] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-report-chart.md")))
        .isEqualTo(
            "# The task report chart\n\n```mermaid\nstateDiagram-v2\n" + regions[3] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-turn-chart.md")))
        .isEqualTo("# The task turn chart\n\n```mermaid\nstateDiagram-v2\n" + regions[4] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-deploy-chart.md")))
        .isEqualTo(
            "# The task deploy chart\n\n```mermaid\nstateDiagram-v2\n" + regions[5] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-session-chart.md")))
        .isEqualTo(
            "# The task session chart\n\n```mermaid\nstateDiagram-v2\n" + regions[14] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-git-chart.md")))
        .isEqualTo("# The task git chart\n\n```mermaid\nstateDiagram-v2\n" + regions[6] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-repo-chart.md")))
        .isEqualTo("# The task repo chart\n\n```mermaid\nstateDiagram-v2\n" + regions[7] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-request-chart.md")))
        .isEqualTo(
            "# The task request chart\n\n```mermaid\nstateDiagram-v2\n" + regions[8] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-checks-chart.md")))
        .isEqualTo(
            "# The task checks chart\n\n```mermaid\nstateDiagram-v2\n" + regions[9] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-approval-chart.md")))
        .isEqualTo(
            "# The task approval chart\n\n```mermaid\nstateDiagram-v2\n" + regions[10] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-master-chart.md")))
        .isEqualTo(
            "# The task master chart\n\n```mermaid\nstateDiagram-v2\n" + regions[13] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-acceptance-chart.md")))
        .isEqualTo(
            "# The task acceptance chart\n\n```mermaid\nstateDiagram-v2\n" + regions[12] + "```\n");
    assertThat(Files.readString(Path.of("../../docs/task-infra-chart.md")))
        .isEqualTo(
            "# The task infra chart\n\n```mermaid\nstateDiagram-v2\n" + regions[11] + "```\n");
  }

  static Stream<Arguments> landings() {
    return Stream.of(
        arguments(
            TaskStatus.IN_PROGRESS,
            new TaskMove.Ran(TaskAction.SHIP, Outcome.Kind.OK),
            TaskStatus.CI_POLLING),
        arguments(
            TaskStatus.IN_PROGRESS,
            new TaskMove.Ran(TaskAction.SHIP, Outcome.Kind.RELAYED),
            TaskStatus.SHIPPING),
        arguments(
            TaskStatus.PLAN_PENDING,
            new TaskMove.Ran(TaskAction.APPROVE_PLAN, Outcome.Kind.RELAYED),
            TaskStatus.IN_PROGRESS),
        arguments(
            TaskStatus.REVIEWED,
            new TaskMove.Ran(TaskAction.ADD_REPO, Outcome.Kind.RELAYED),
            TaskStatus.IN_PROGRESS),
        arguments(
            TaskStatus.REVIEWED,
            new TaskMove.Ran(TaskAction.DEPLOY, Outcome.Kind.OK),
            TaskStatus.DEPLOYED),
        arguments(
            TaskStatus.REVIEWED,
            new TaskMove.Ran(TaskAction.DEPLOY, Outcome.Kind.CONFLICT),
            TaskStatus.DEPLOY_CONFLICT),
        arguments(
            TaskStatus.DEPLOYED,
            new TaskMove.Ran(TaskAction.REVERT, Outcome.Kind.OK),
            TaskStatus.REVERTED),
        arguments(
            TaskStatus.DEPLOYED,
            new TaskMove.Ran(TaskAction.REVERT, Outcome.Kind.CONFLICT),
            TaskStatus.DEPLOY_CONFLICT),
        arguments(
            TaskStatus.REVERTED,
            new TaskMove.Ran(TaskAction.REVERT, Outcome.Kind.PARTIAL),
            TaskStatus.DEPLOYED),
        arguments(
            TaskStatus.REVIEWED,
            new TaskMove.Ran(TaskAction.DONE, Outcome.Kind.GONE),
            TaskStatus.DONE),
        arguments(
            TaskStatus.IN_PROGRESS,
            new TaskMove.Reported(TaskStatus.REVIEW_PENDING, false),
            TaskStatus.REVIEW_PENDING),
        arguments(
            TaskStatus.IN_PROGRESS,
            new TaskMove.Reported(TaskStatus.REVIEW_PENDING, true),
            TaskStatus.VERIFYING),
        arguments(
            TaskStatus.DEPLOY_CONFLICT,
            new TaskMove.Reported(TaskStatus.SHIPPING, false),
            TaskStatus.DEPLOY_CONFLICT),
        arguments(
            TaskStatus.NEW,
            new TaskMove.Reported(TaskStatus.PLAN_PENDING, false),
            TaskStatus.PLAN_PENDING),
        arguments(
            TaskStatus.CI_FAILED,
            new TaskMove.Reported(TaskStatus.CI_POLLING, false),
            TaskStatus.CI_POLLING));
  }

  @ParameterizedTest
  @MethodSource("landings")
  void landsTaskOnlyWhereTheChartDrawsTheMoveFromItsStatus(
      TaskStatus from, TaskMove move, TaskStatus to) {
    assertThat(taskChart.land(from, move)).contains(to);
  }

  @Test
  void taskReachesDoneByTheHumansVerbsAloneWhenNoRoleIsComposed() {
    TaskChart noRole = new TaskChart(new Composition(List.of()));
    Facts facts =
        Facts.defaults()
            .withDelivery(
                Facts.Delivery.defaults()
                    .withHasReviewRequest(true)
                    .withLiveDeploy(true)
                    .withChecksGreen(true));
    FlowRules rules = new FlowRules(noRole);

    assertThat(rules.allows(TaskStatus.IN_PROGRESS, TaskAction.SHIP, facts)).isTrue();
    assertThat(
            noRole.land(TaskStatus.IN_PROGRESS, new TaskMove.Ran(TaskAction.SHIP, Outcome.Kind.OK)))
        .contains(TaskStatus.CI_POLLING);
    assertThat(ReportLandings.ticks(TaskStatus.CI_POLLING, TaskStatus.REVIEWED)).isTrue();
    assertThat(rules.allows(TaskStatus.REVIEWED, TaskAction.DEPLOY, facts)).isTrue();
    assertThat(
            noRole.land(TaskStatus.REVIEWED, new TaskMove.Ran(TaskAction.DEPLOY, Outcome.Kind.OK)))
        .contains(TaskStatus.DEPLOYED);
    assertThat(rules.allows(TaskStatus.DEPLOYED, TaskAction.DONE, facts)).isTrue();
    assertThat(
            noRole.land(TaskStatus.DEPLOYED, new TaskMove.Ran(TaskAction.DONE, Outcome.Kind.GONE)))
        .contains(TaskStatus.DONE);
  }

  @Test
  void landsDeployedWhenTheSessionDeclinedTheOpenAcceptanceRoundWithNoChanges() {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("lifecycle", "IN_PROGRESS");
    plain.put("turn", "OPEN");
    plain.put("acceptance", "ROUND_OPEN");

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(
                    false,
                    Map.of("acceptance", CheckerPhase.ROUND_OPEN),
                    Facts.defaults(),
                    ChartFacts.PROJECTED),
                new TaskMove.Checked.RoundDeclined(
                    "acceptance", AgentReport.NO_CHANGES, TaskStatus.IN_PROGRESS));

    assertThat(stepped.configuration().toPlain()).containsEntry("lifecycle", "DEPLOYED");
    assertThat(stepped.effects()).contains(new TaskEffect.DeclinesRound("acceptance"));
  }

  @Test
  void greenChecksReadAtCiPollingLeavesTheLifecycleToTheTick() {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("lifecycle", "CI_POLLING");
    plain.put("request", "OPEN");
    plain.put("turn", "CLOSED");

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(
                    false,
                    Map.of(),
                    Facts.defaults().withDelivery(Facts.Delivery.defaults().withChecksGreen(true)),
                    ChartFacts.PROJECTED,
                    false,
                    false,
                    true,
                    false),
                new HostMove.ChecksRead(
                    new Generation(Generation.Kind.HEAD, ""),
                    Pipeline.GREEN,
                    new PushedTips("aaa"),
                    true,
                    List.of()));

    assertThat(stepped.configuration().toPlain())
        .containsEntry("checks", "READ")
        .containsEntry("lifecycle", "CI_POLLING");
  }
}
