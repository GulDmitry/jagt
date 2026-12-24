package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ShipDescriptionTest {

  @Test
  @Tag("scenario:protocol/a-ship-of-a-templated-project")
  void endsWithTheMastersVerdictAfterTheSectionsInTheirOrder() {
    String instruction = ShipDescription.of(List.of("Behaviour", "Risks"), "ready");

    assertThat(instruction).contains("Behaviour, Risks").endsWith("\"Review verdict: ready\".\n");
  }

  @Test
  @Tag("scenario:protocol/no-template")
  void saysNothingWhereTheTemplateNamesNoSection() {
    assertThat(ShipDescription.of(List.of(), "ready")).isEmpty();
  }
}
