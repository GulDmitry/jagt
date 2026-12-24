package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.worktree.LineChange;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MarkdownHtmlTest {

  @Nested
  class SafeRendering {
    @Test
    void anAgentsRawScriptComesBackEscapedSoItCannotRunOnTheBoard() {
      String html =
          MarkdownHtml.render("<script>alert(1)</script>\n\ntext <img src=x onerror=alert(1)>");

      assertThat(html).doesNotContain("<script").doesNotContain("<img").contains("&lt;script&gt;");
    }

    @Test
    void javascriptLinkLosesItsTarget() {
      String html = MarkdownHtml.render("[open](javascript:alert(1))");

      assertThat(html).doesNotContain("javascript:");
    }

    @Test
    void anImageIsItsAltTextSoTheBoardFetchesNothing() {
      String html =
          MarkdownHtml.render("before ![the diagram](https://example.com/beacon.png) after");

      assertThat(html)
          .doesNotContain("<img")
          .doesNotContain("example.com")
          .contains("before the diagram after");
    }

    @Test
    void mermaidFenceKeepsItsLanguageMarkerAndEscapedBodyForThePageToDraw() {
      String html = MarkdownHtml.render("```mermaid\nsequenceDiagram\nA->>B: <go>\n```");

      assertThat(html)
          .contains("<code class=\"language-mermaid\">")
          .contains("A-&gt;&gt;B: &lt;go&gt;");
    }

    @Test
    void markdownTableIsRenderedAsTable() {
      String html = MarkdownHtml.render("| a | b |\n|---|---|\n| 1 | 2 |");

      assertThat(html).contains("<table>").contains("<td>1</td>");
    }
  }

  @Nested
  class ChangedMarks {
    @Test
    void changedParagraphIsMarkedAndAnUnchangedOneIsNot() {
      String html =
          MarkdownHtml.render(
              "# Plan\n\nkeep this\n\nnew words\n",
              new LineChange(Set.of(4), Map.of(4, List.of("old words"))));

      assertThat(html).contains("<p class=\"changed\">new words</p>").contains("<p>keep this</p>");
    }

    @Test
    void changedListItemAndTableRowAreMarked() {
      String html =
          MarkdownHtml.render(
              "- a\n- b2\n\n| x | y |\n|---|---|\n| 1 | 9 |\n",
              new LineChange(Set.of(1, 5), Map.of()));

      assertThat(html)
          .contains("<li class=\"changed\">b2</li>")
          .contains("<li>a</li>")
          .contains("<tr class=\"changed\">");
    }

    @Test
    void changedHeadingIsMarked() {
      String html = MarkdownHtml.render("# Plan v2\n", new LineChange(Set.of(0), Map.of()));

      assertThat(html).contains("<h1 class=\"changed\">Plan v2</h1>");
    }

    @Test
    void changedFencedCodeBlockIsMarked() {
      String html = MarkdownHtml.render("```\nrun it\n```\n", new LineChange(Set.of(1), Map.of()));

      assertThat(html).contains("<pre class=\"changed\">");
    }

    @Test
    void changedIndentedCodeBlockIsMarked() {
      String html = MarkdownHtml.render("    run it\n", new LineChange(Set.of(0), Map.of()));

      assertThat(html).contains("<pre class=\"changed\">");
    }
  }

  @Nested
  class RemovedLines {
    @Test
    void removedLineIsShownStruckBeforeTheLineItStoodBefore() {
      String html =
          MarkdownHtml.render(
              "# Plan\n\nship\n", new LineChange(Set.of(), Map.of(2, List.of("retry once", ""))));

      assertThat(html).contains("<p class=\"removed\">retry once</p>\n<p>ship</p>");
    }

    @Test
    void removedLineIsShownEscapedLikeAnyText() {
      String html =
          MarkdownHtml.render(
              "ship\n", new LineChange(Set.of(), Map.of(0, List.of("<script>x</script>"))));

      assertThat(html).doesNotContain("<script").contains("&lt;script&gt;");
    }

    @Test
    void lineRemovedFromTheEndIsShownStruckAfterTheLastLine() {
      String html =
          MarkdownHtml.render("ship\n", new LineChange(Set.of(), Map.of(1, List.of("announce"))));

      assertThat(html).contains("<p>ship</p>\n<p class=\"removed\">announce</p>");
    }
  }

  @Nested
  class CollapsedSections {
    @Test
    @Tag("scenario:board-diff/a-plan-written-then-opened")
    void detailsSectionWithItsSummaryRendersWithoutTheOpenAttribute() {
      String html =
          MarkdownHtml.render(
              "<details>\n<summary>Files to create</summary>\n\n- a\n\n</details>\n");

      assertThat(html)
          .contains("<details><summary>Files to create</summary>")
          .contains("<li>a</li>")
          .contains("</details>")
          .doesNotContain("open");
    }

    @Test
    @Tag("scenario:board-diff/a-line-changed-inside-a-collapsed-section")
    void summaryIsMarkedWhenLineInsideItsSectionChanged() {
      String html =
          MarkdownHtml.render(
              "# Plan\n\n<details>\n<summary>Files</summary>\n\n- a\n- b2\n\n</details>\n",
              new LineChange(Set.of(6), Map.of()));

      assertThat(html).contains("<summary class=\"changed\">Files</summary>");
    }

    @Test
    @Tag("scenario:board-diff/a-line-changed-inside-a-collapsed-section")
    void summaryIsMarkedWhenLineInsideItsSectionLeft() {
      String html =
          MarkdownHtml.render(
              "# Plan\n\n<details>\n<summary>Files</summary>\n\n- a\n\n</details>\n",
              new LineChange(Set.of(), Map.of(6, List.of("- b"))));

      assertThat(html).contains("<summary class=\"changed\">Files</summary>");
    }

    @Test
    @Tag("scenario:board-diff/a-line-changed-inside-a-collapsed-section")
    void summaryStaysPlainWhenOnlyLineOutsideItsSectionChanged() {
      String html =
          MarkdownHtml.render(
              "# Plan v2\n\n<details>\n<summary>Files</summary>\n\n- a\n\n</details>\n\nafter\n",
              new LineChange(Set.of(0, 9), Map.of(2, List.of("before"))));

      assertThat(html)
          .contains("<summary>Files</summary>")
          .doesNotContain("<summary class=\"changed\">");
    }

    @Test
    @Tag("scenario:board-diff/a-line-changed-inside-a-collapsed-section")
    void onlyTheSectionHoldingTheChangedLineHasItsSummaryMarked() {
      String html =
          MarkdownHtml.render(
              """
              <details>
              <summary>One</summary>

              - a

              </details>

              <details>
              <summary>Two</summary>

              - b

              </details>
              """,
              new LineChange(Set.of(10), Map.of()));

      assertThat(html)
          .contains("<summary>One</summary>")
          .contains("<summary class=\"changed\">Two</summary>");
    }

    @Test
    @Tag("scenario:board-diff/html-that-is-no-section")
    void detailsNeverClosedStaysEscapedText() {
      String html = MarkdownHtml.render("<details>\n<summary>Files</summary>\n\nbody\n");

      assertThat(html).doesNotContain("<details").contains("&lt;details&gt;");
    }

    @Test
    @Tag("scenario:board-diff/html-that-is-no-section")
    void summaryHoldingTagMakesTheSectionEscapedText() {
      String html =
          MarkdownHtml.render(
              "<details>\n<summary><script>alert(1)</script></summary>\n\nbody\n\n</details>\n");

      assertThat(html).doesNotContain("<script").doesNotContain("<details");
    }

    @Test
    @Tag("scenario:board-diff/html-that-is-no-section")
    void detailsCarryingAttributeStaysEscapedText() {
      String html = MarkdownHtml.render("<details open onclick=x>\n\nbody\n\n</details>\n");

      assertThat(html).doesNotContain("<details").contains("&lt;details open onclick=x&gt;");
    }
  }
}
