package dev.jagt.orchestrator.adapter.diagram;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Test;

class MermaidDiagramCheckTest {

  private final MermaidDiagramCheck check = new MermaidDiagramCheck(new MermaidBundle());

  @Test
  void findsNoErrorInSequenceDiagramThatParses() {
    assertThat(check.firstError("sequenceDiagram\n  A->>B: hello\n"))
        .isInstanceOf(Reading.Gone.class);
  }

  @Test
  void namesTheParsersFirstErrorLineOfSemicolonInsideLabel() {
    assertThat(check.firstError("sequenceDiagram\n  A->>B: x; y: z\n"))
        .isInstanceOfSatisfying(
            Reading.Read.class,
            read -> assertThat((String) read.value()).startsWith("Parse error on line " + 2));
  }

  @Test
  void checksTwoFencesOneAfterTheOther() {
    assertThat(check.firstError("erDiagram\n  A ||--o{ B : has\n"))
        .isInstanceOf(Reading.Gone.class);
    assertThat(check.firstError("sequenceDiagram\n  A->>B: x; y: z\n"))
        .isInstanceOf(Reading.Read.class);
  }
}
