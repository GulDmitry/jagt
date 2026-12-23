package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class StepPolicyRenderTest {

  @Test
  void showsTheRowOfEveryStepOnTheArchitecturePage() throws IOException {
    Function<Decision, String> ending =
        decision ->
            switch (decision) {
              case Decision.Stop stop -> "stop " + stop.stop().trigger();
              case Decision.Land land -> "move " + land.move().getClass().getSimpleName();
              case null, default -> throw new IllegalStateException("ending");
            };
    String rows =
        ProgressStep.ALL.stream()
            .map(step -> StepPolicy.of(step, Budgets.uniform(Duration.ZERO)))
            .map(policy ->
                "| %s | %d | %d | %d | %s |\n"
                    .formatted(
                        policy.step().id(),
                        policy.retries(),
                        policy.restarts(),
                        policy.redReads(),
                        ending.apply(policy.ending(0).orElseThrow())))
            .collect(Collectors.joining());

    assertThat(Files.readString(Path.of("../../docs/c4.md")))
        .contains(
            "| step | retries | restarts | red reads | ending |\n"
                + "|------|---------|----------|-----------|--------|\n"
                + rows);
  }
}
