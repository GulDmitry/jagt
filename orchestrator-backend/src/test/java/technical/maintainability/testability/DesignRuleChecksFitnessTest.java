package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DesignRuleChecksFitnessTest {

  private static final Set<String> KNOWN = Set.of("card-edge-3px", "BoardStyleguideTest");

  @Test
  void bulletNamingKnownCheckHoldsNothingAgainstIt() {
    String doc = "# Marks\n\n- card edge, 3px <!-- check: card-edge-3px -->\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains)).isEmpty();
  }

  @Test
  void bulletWithNoMarkerIsFinding() {
    String doc = "- card edge, 3px\n- a mark <!-- check: card-edge-3px -->\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains))
        .containsExactly("no check marker, d.md: - card edge, 3px");
  }

  @Test
  void markerNamingNoExistingCheckIsFinding() {
    String doc = "- a mark <!-- check: card-edge-3px, no-such-check -->\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains))
        .singleElement()
        .asString()
        .startsWith("check 'no-such-check' not found");
  }

  @Test
  void ruleMayBeJudgedByHumanOnlyWithItsReason() {
    String doc = "- a: <!-- check: none: judged by the ux review -->\n- b: <!-- check: none -->\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains))
        .containsExactly("none without a reason, d.md: - b: <!-- check: none -->");
  }

  @Test
  void aTableTakesItsMarkerFromTheLineRightAfterItsLastRow() {
    String doc =
        "| a | b |\n|---|---|\n| 1 | 2 |\n<!-- check: BoardStyleguideTest -->\n\n| c |\n|---|\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains))
        .containsExactly("no check marker, d.md: | c |");
  }

  @Test
  void aWrappedBulletTakesItsMarkerFromItsContinuationLine() {
    String doc = "- a long rule that wraps\n  onto a second line <!-- check: card-edge-3px -->\n";

    assertThat(DesignRuleChecksFitness.blocks(doc.lines().toList())).hasSize(1);
    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains)).isEmpty();
  }

  @Test
  void starNamesEveryCheckOfPrefix() {
    String doc = "- a mark <!-- check: card-*, nope-* -->\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, id -> id.equals("card-*")))
        .singleElement()
        .asString()
        .startsWith("check 'nope-*' not found");
  }

  @Test
  void markerMayWrapOverSeveralLines() {
    String doc = "- a mark <!-- check: card-edge-3px,\n  BoardStyleguideTest -->\n";

    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains)).isEmpty();
  }

  @Test
  void tableTakesItsMarkerFromWrappedCommentAfterItsLastRow() {
    String doc = "| a |\n|---|\n| 1 |\n<!-- check: card-edge-3px,\nBoardStyleguideTest -->\n";

    assertThat(DesignRuleChecksFitness.blocks(doc.lines().toList())).hasSize(1);
    assertThat(DesignRuleChecksFitness.findings("d.md", doc, KNOWN::contains)).isEmpty();
  }

  @Test
  void headingsAndTheNavigationLineAreNoRules() {
    String doc = "# Title\n\n[← back](x.md) · [next](y.md)\n\n## Section\n";

    assertThat(DesignRuleChecksFitness.blocks(doc.lines().toList())).isEqualTo(List.of());
  }
}
