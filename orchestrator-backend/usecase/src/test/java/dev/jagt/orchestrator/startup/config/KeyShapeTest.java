package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.ConfigFile;
import java.util.List;
import org.junit.jupiter.api.Test;

class KeyShapeTest {

  @Test
  void namesTheWrittenNameOfRenamedFieldAndTheFieldsOfUnwrappedOnes() {
    assertThat(KeyShape.of(ConfigFile.class).names())
        .contains("master", "agent", "roles", "projects", "viewer")
        .doesNotContain("arbiter", "sessions", "reviewing", "outside");
  }

  @Test
  void descendsIntoMapValueAsItsType() {
    KeyShape projects = KeyShape.of(ConfigFile.class).child("projects").orElseThrow();

    assertThat(projects.child("demo").orElseThrow().names()).contains("path", "baseBranch");
  }

  @Test
  void descendsIntoTheElementOfList() {
    KeyShape tiers =
        KeyShape.of(ConfigFile.class)
            .child("agent")
            .orElseThrow()
            .child("tiers")
            .orElseThrow()
            .element();

    assertThat(tiers.names()).containsExactly("cli", "effort", "model");
  }

  @Test
  void knowsNoKeyBelowRecordThatDoesNotWriteIt() {
    assertThat(KeyShape.of(Rung.class).child("clii")).isEmpty();
  }

  @Test
  void takesAnyKeyBelowScalar() {
    assertThat(KeyShape.of(Rung.class).child("cli").orElseThrow().child("any")).isPresent();
  }

  @Test
  void joinsRecordAndMountUnderOneName() {
    KeyShape shape = KeyShape.of(Rung.class).mountedAt(List.of("cli", "extra"), Object.class);

    assertThat(shape.child("cli").orElseThrow().names()).containsExactly("extra");
  }
}
