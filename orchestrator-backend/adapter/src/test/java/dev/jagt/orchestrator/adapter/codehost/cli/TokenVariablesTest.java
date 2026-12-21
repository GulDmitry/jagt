package dev.jagt.orchestrator.adapter.codehost.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TokenVariablesTest {

  @Test
  void namesTheFirstVariableTheEnvironmentGivesNonBlankValueFor() {
    TokenVariables tokens =
        new TokenVariables(
            name -> Optional.of("A_TOKEN".equals(name) ? " " : "secret"),
            List.of("A_TOKEN", "B_TOKEN", "C_TOKEN"));

    assertThat(tokens.set()).isEqualTo("B_TOKEN");
  }

  @Test
  void namesNoneWhenTheEnvironmentSetsNone() {
    TokenVariables tokens = new TokenVariables(_ -> Optional.empty(), List.of("A_TOKEN"));

    assertThat(tokens.set()).isEmpty();
  }

  @Test
  void readsTheEnvironmentMapItIsGiven() {
    TokenVariables tokens =
        TokenVariables.ofEnvironment(Map.of("B_TOKEN", "secret"), "A_TOKEN", "B_TOKEN");

    assertThat(tokens.set()).isEqualTo("B_TOKEN");
  }
}
