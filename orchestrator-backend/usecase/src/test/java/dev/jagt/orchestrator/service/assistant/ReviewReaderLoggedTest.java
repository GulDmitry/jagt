package dev.jagt.orchestrator.service.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.agent.mcp.McpVerdict;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReviewReaderLoggedTest {

  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final McpHealth mcp = mock(McpHealth.class);
  private final UsageTracker usage = mock(UsageTracker.class);
  private final ReviewReader reader =
      new ReviewReader(assistants, mcp, usage, RetryPolicy.PAID_READ);

  @Test
  void warnsWhichMcpStateStandsBehindTheRequestTheHostDeniesAtReview() {
    when(mcp.verdict()).thenReturn(McpVerdict.noneDown());
    when(assistants.codeHost().readReview("https://host/g/p/-/merge_requests/7"))
        .thenReturn(
            Billed.read(
                new ReviewFacts(
                    new ReviewFacts.Request(false, false, false, false, 0),
                    new ReviewFacts.Pipeline("unknown", "", ""),
                    new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                TokenUsage.NONE));

    try (FakeLogCapture log = new FakeLogCapture(ReviewReader.class)) {
      reader.read("ABC-1", "https://host/g/p/-/merge_requests/7");

      assertThat(log.events())
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("mcp=none-reported"));
    }
  }

  @Test
  void chargesTheTaskForTheCallPaidOutsideReads() {
    reader.charge("ABC-1", new TokenUsage(1, 10, 0, 1, 0.5));

    verify(usage).chargeTask("ABC-1", new TokenUsage(1, 10, 0, 1, 0.5));
  }
}
