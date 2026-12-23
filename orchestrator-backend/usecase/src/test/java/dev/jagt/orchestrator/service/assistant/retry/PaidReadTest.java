package dev.jagt.orchestrator.service.assistant.retry;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PaidReadTest {

  @Test
  void stopsAskingOnceTheCallerIsInterruptedAndKeepsTheInterruption() {
    AtomicInteger asked = new AtomicInteger();
    RetryPolicy policy = new RetryPolicy(3, Duration.ofMillis(1), Duration.ofMinutes(2));
    Thread.currentThread().interrupt();

    Answer<String> answer =
        PaidRead.untilUsable(
            policy,
            "ABC-1",
            _ -> {
              asked.incrementAndGet();
              return new Answer<>(Optional.empty(), TokenUsage.NONE);
            },
            _ -> List.of(),
            _ -> true);

    assertThat(Thread.interrupted()).isTrue();
    assertThat(asked).hasValue(1);
    assertThat(answer.facts()).isEmpty();
  }

  @Test
  void keepsEveryCallTheReadGateRefusedOnTheAnswerTheReadEnds() {
    RetryPolicy policy = new RetryPolicy(3, Duration.ofMillis(1), Duration.ofMinutes(2));

    Answer<String> answer =
        PaidRead.untilWithoutViolations(
            policy,
            "ABC-1",
            _ -> new Answer<>(Optional.of("x"), TokenUsage.NONE, "", 2, Optional.empty()),
            _ -> List.of(new Violation("f", "bad")));

    assertThat(answer.refusals()).isEqualTo(2);
  }

  @Test
  void asksOnceWhenTheReadGateRefusedTool() {
    AtomicInteger asked = new AtomicInteger();
    RetryPolicy policy = new RetryPolicy(3, Duration.ofMillis(1), Duration.ofMinutes(2));

    Answer<String> answer =
        PaidRead.untilUsable(
            policy,
            "ABC-1",
            _ -> {
              asked.incrementAndGet();
              return new Answer<>(
                  Optional.empty(), TokenUsage.NONE, "jagt refuses mcp__acme__tool", true);
            },
            _ -> List.of(),
            _ -> true);

    assertThat(asked).hasValue(1);
    assertThat(answer.refused()).isTrue();
    assertThat(answer.failure()).isEqualTo("jagt refuses mcp__acme__tool");
  }
}
