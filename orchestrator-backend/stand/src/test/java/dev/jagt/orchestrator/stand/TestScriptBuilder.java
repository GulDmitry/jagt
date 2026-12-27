package dev.jagt.orchestrator.stand;

import java.time.Duration;
import java.util.List;
import lombok.With;

@With
public record TestScriptBuilder(Duration timeout) {

  public static TestScriptBuilder script() {
    return new TestScriptBuilder(Duration.ofSeconds(30));
  }

  public Script build() {
    return new Script("ABC-42", null, "DONE", timeout, Duration.ZERO, List.of(), false, false);
  }
}
