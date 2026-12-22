package dev.jagt.orchestrator.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class MermaidFencesTest {

  @Test
  void numbersEveryMermaidFenceAndNamesTheLineItOpensOn() {
    String markdown =
        """
        # Picture
        ```mermaid
        sequenceDiagram
          A->>B: x
        ```
        text
        ```
        ascii
        ```
        ```mermaid
        erDiagram
        ```
        """;

    List<MermaidFences.Fence> fences = MermaidFences.of(markdown);

    assertThat(fences)
        .containsExactly(
            new MermaidFences.Fence(1, 2, "sequenceDiagram\n  A->>B: x\n"),
            new MermaidFences.Fence(2, 10, "erDiagram\n"));
  }

  @Test
  void findsNoFenceInTextWithOnlyAsciiSketches() {
    assertThat(MermaidFences.of("```\n+--+\n```\n")).isEmpty();
  }
}
