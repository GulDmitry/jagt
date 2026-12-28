package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AgentStatusMessageAllowedReplyTest {

  private final MessageContext allowing =
      MessageContext.NONE.withAllowed(
          Map.of(TaskStatus.IN_PROGRESS, Set.of(AgentReport.PLAIN, AgentReport.QUESTION)));

  @Test
  void refusesStatusTheOpenStepDoesNotTakeNamingWhatItTakes() {
    var said =
        new AgentStatusMessage(
            "REVIEW_PENDING",
            "fixed",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "work done, ready for review",
            Map.of());

    assertThat(said.violations(allowing))
        .singleElement()
        .satisfies(violation ->
            assertThat(violation)
                .hasToString(
                    "status: a reply the open step takes, not REVIEW_PENDING with outcome"
                        + " progress; it takes IN_PROGRESS with outcome progress, question"));
  }

  @Test
  void refusesKindTheOpenStepDoesNotTakeAtStatusItTakes() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "needs a grant",
            "permission",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "the CLI denied the call",
            Map.of());

    assertThat(said.violations(allowing)).extracting(Violation::field).containsExactly("status");
  }

  @Test
  void acceptsReplyTheOpenStepTakes() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "which table?",
            "question",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "the schema names two tables",
            Map.of());

    assertThat(said.violations(allowing)).isEmpty();
  }
}
