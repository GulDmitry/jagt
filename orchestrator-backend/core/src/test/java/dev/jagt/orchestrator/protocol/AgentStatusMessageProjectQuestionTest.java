package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentStatusMessageProjectQuestionTest {

  private final MessageContext context =
      new MessageContext(List.of("api"), false, List.of("api", "registry"));

  @Test
  void carriesTheProjectQuestionNeedsWhenItIsConfiguredAndNotOnTheTask() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "needs the registry",
            "question",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            new Blocked("registry", null),
            null,
            Map.of());

    assertThat(said.reportViolations(context)).isEmpty();
    assertThat(said.accepted(context).orElseThrow().blocked().needsProject()).isEqualTo("registry");
  }

  @Test
  void refusesProjectNoConfigurationHasNamingTheOnesThereAre() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "needs it",
            "question",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            new Blocked("ghost", null),
            null,
            Map.of());

    assertThat(said.reportViolations(context))
        .singleElement()
        .satisfies(violation -> {
          assertThat(violation.field()).isEqualTo("needsProject");
          assertThat(violation.expected()).contains("not configured").contains("[api, registry]");
        });
  }

  @Test
  void refusesProjectTheTaskAlreadyHoldsNamingItsProjects() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "needs it",
            "question",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            new Blocked("api", null),
            null,
            Map.of());

    assertThat(said.reportViolations(context))
        .singleElement()
        .satisfies(violation -> {
          assertThat(violation.field()).isEqualTo("needsProject");
          assertThat(violation.expected()).contains("already on this task").contains("[api]");
        });
  }

  @Test
  void refusesProjectNeededOutsideQuestion() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            "progress",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            new Blocked("registry", null),
            null,
            Map.of());

    assertThat(said.reportViolations(context))
        .singleElement()
        .satisfies(
            violation -> assertThat(violation.expected()).isEqualTo("only with outcome=question"));
  }
}
