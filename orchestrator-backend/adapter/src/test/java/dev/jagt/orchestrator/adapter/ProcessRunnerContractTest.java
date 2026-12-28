package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.Processes.Result;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

abstract class ProcessRunnerContractTest {

  private static final Duration TIMEOUT = Duration.ofSeconds(10);

  static final List<String> PRINTING_HI = List.of("sh", "-c", "printf hi");
  static final List<String> FAILING = List.of("sh", "-c", "echo bad >&2; exit 3");
  static final List<String> LINGERING = List.of("sleep", "30");

  abstract Processes processes();

  @Test
  void answersTheExitCodeAndStreamsOfCommandThatRan() {
    Result result = processes().run(null, TIMEOUT, PRINTING_HI);

    assertThat(result).isEqualTo(new Result(0, "hi", ""));
  }

  @Test
  void answersNonZeroExitAsResultNotAsFailure() {
    Result result = processes().run(null, TIMEOUT, FAILING);

    assertThat(result).isEqualTo(new Result(3, "", "bad"));
  }

  @Test
  void answersTheSameWithAnEnvironment() {
    Result result = processes().run(null, TIMEOUT, Map.of("A", "b"), PRINTING_HI);

    assertThat(result).isEqualTo(new Result(0, "hi", ""));
  }

  @Test
  void failsForCommandThatCannotStart() {
    assertThatThrownBy(() -> processes().run(null, TIMEOUT, List.of("jagt-no-such-binary")))
        .isInstanceOf(Processes.CommandFailed.class);
  }

  @Test
  void detachedCommandLivesUntilItIsDestroyed() throws InterruptedException {
    Process detached = processes().runDetached(null, LINGERING);

    assertThat(detached.isAlive()).isTrue();

    detached.destroy();
    detached.waitFor();
  }

  @Test
  void failsForDetachedCommandThatCannotStart() {
    assertThatThrownBy(() -> processes().runDetached(null, List.of("jagt-no-such-binary")))
        .isInstanceOf(Processes.CommandFailed.class);
  }
}
