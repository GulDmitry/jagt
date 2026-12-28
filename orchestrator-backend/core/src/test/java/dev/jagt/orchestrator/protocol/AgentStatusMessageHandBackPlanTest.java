package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

class AgentStatusMessageHandBackPlanTest {

  private final MessageContext context =
      new MessageContext(List.of("api"), false, List.of("api", "registry"));

  static Stream<Arguments> uncheckedLists() {
    return Stream.of(
        arguments(
            new Blocked(null, List.of(" lint ", "", "lint", "sonar")), List.of("lint", "sonar")),
        arguments(new Blocked(null, List.of()), List.of()),
        arguments(Blocked.none(), null));
  }

  @Test
  void handsBackTheStatusAndTheHumansHalfOfTheMessageSeparately() {
    var said = AgentStatusMessage.of("REVIEW_PENDING", "all handled").withOutcome("no_changes");

    Reported accepted = said.accepted(MessageContext.NONE).orElseThrow();
    assertThat(accepted.status()).isEqualTo(TaskStatus.REVIEW_PENDING);
    assertThat(accepted.detail()).isEqualTo("all handled");
  }

  @Test
  void refusesPlanHandBackThatLeavesOutSwitchThatIsOn() {
    var said =
        new AgentStatusMessage(
            "PLAN_PENDING",
            "plan ready",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "plan written for approval",
            Map.of());

    assertThat(said.violations(MessageContext.NONE.withSwitchesOn(List.of("visualize"))))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("switches"))
        .satisfies(violation -> assertThat(violation.expected()).contains("visualize"));
  }

  @Test
  void refusesPlanHandBackJudgingVisualizeYesWhileThePictureIsMissing() {
    var said =
        new AgentStatusMessage(
            "PLAN_PENDING",
            "plan ready",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "plan written for approval",
            Map.of("visualize", "yes — a new table"));

    assertThat(
            said.violations(
                MessageContext.NONE
                    .withSwitchesOn(List.of("visualize"))
                    .withVisualProblem(() -> "write task_visual.md first")))
        .singleElement()
        .satisfies(violation -> assertThat(violation.expected()).contains("task_visual.md"));
  }

  @Test
  void acceptsPlanHandBackJudgingVisualizeYesOnceThePictureIsThere() {
    var said =
        new AgentStatusMessage(
            "PLAN_PENDING",
            "plan ready",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "plan written for approval",
            Map.of("visualize", "yes — a new table"));

    assertThat(said.violations(MessageContext.NONE.withSwitchesOn(List.of("visualize")))).isEmpty();
  }

  @Test
  void acceptsPlanHandBackJudgingVisualizeNoWhileThePictureIsMissing() {
    var said =
        new AgentStatusMessage(
            "PLAN_PENDING",
            "plan ready",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "plan written for approval",
            Map.of("visualize", "no — a two-line fix"));

    assertThat(
            said.violations(
                MessageContext.NONE
                    .withSwitchesOn(List.of("visualize"))
                    .withVisualProblem(() -> "write task_visual.md first")))
        .isEmpty();
  }

  @Test
  void owesNoSwitchOnLaterReportThatHandsBackNoPlan() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "back to work",
            Map.of());

    assertThat(said.violations(MessageContext.NONE.withSwitchesOn(List.of("visualize")))).isEmpty();
  }

  @Test
  void carriesTheJudgementsOfAnAcceptedReport() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "starting work",
            Map.of("visualize", "no — config-only change"));

    assertThat(said.accepted(MessageContext.NONE).orElseThrow().switches())
        .containsExactly(Map.entry("visualize", "no — config-only change"));
  }

  @Test
  void readsTheFlatReportJsonAndWritesItBackEqual() throws Exception {
    var mapper = JsonMapper.builder().build();
    var flat =
        """
        {"status":"CI_POLLING","message":"shipped","outcome":"progress",
         "reviewRequestUrl":"https://host/mr/9","reviewRequests":{"api":"https://host/api/mr/1"},
         "reportSections":{"Risks":"none known"},
         "taskId":"ABC-9","needsProject":"web","unverified":["lint","sonar"],"why":"request opened","switches":{"visualize":"no"}}\
        """;

    var said = mapper.readValue(flat, AgentStatusMessage.class);

    assertThat(mapper.readTree(mapper.writeValueAsString(said))).isEqualTo(mapper.readTree(flat));
  }

  @ParameterizedTest
  @MethodSource("uncheckedLists")
  void carriesTheChecksNobodyRanAndKeepsAnEmptyListApartFromNoList(
      Blocked blocked, @Nullable List<String> expected) {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "shipped",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            blocked,
            null,
            Map.of());

    assertThat(said.accepted(context).orElseThrow().blocked().unverified()).isEqualTo(expected);
  }
}
