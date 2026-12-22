package dev.jagt.orchestrator.adapter.diagram;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MermaidDiagramCheckTest {

  private final MermaidDiagramCheck check = new MermaidDiagramCheck(new MermaidBundle());

  @Test
  void findsNoErrorInSequenceDiagramThatParses() {
    assertThat(check.firstError("sequenceDiagram\n  A->>B: hello\n")).isEmpty();
  }

  @Test
  void namesTheParsersFirstErrorLineOfSemicolonInsideLabel() {
    assertThat(check.firstError("sequenceDiagram\n  A->>B: x; y: z\n"))
        .hasValueSatisfying(error -> assertThat(error).startsWith("Parse error on line " + 2));
  }

  @Test
  void checksTwoFencesOneAfterTheOther() {
    assertThat(check.firstError("erDiagram\n  A ||--o{ B : has\n")).isEmpty();
    assertThat(check.firstError("sequenceDiagram\n  A->>B: x; y: z\n")).isPresent();
  }
}
