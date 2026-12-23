package dev.jagt.orchestrator.port.agent.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class McpVerdictTest {

  @Test
  void isDownWhenServersAreNamedDown() {
    McpVerdict verdict = McpVerdict.down(List.of("tracker (needs authentication)"));

    assertThat(verdict.isDown()).isTrue();
    assertThat(verdict.servers()).containsExactly("tracker (needs authentication)");
  }

  @Test
  void isNotDownWhenNoServerIsDownOrNoneWasNamedOrTheCliCouldNotSay() {
    assertThat(McpVerdict.noneDown().isDown()).isFalse();
    assertThat(McpVerdict.noneNamed().isDown()).isFalse();
    assertThat(McpVerdict.unknown().isDown()).isFalse();
  }
}
