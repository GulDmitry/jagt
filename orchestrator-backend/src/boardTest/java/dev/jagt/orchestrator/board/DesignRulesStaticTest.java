package dev.jagt.orchestrator.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DesignRulesStaticTest {

  private static final Path BOARD = Path.of("../board");
  private static final Pattern DOCUMENTED_TOKEN =
      Pattern.compile("^- `(--[\\w-]+)` `(#\\w+)` / `(#\\w+)`", Pattern.MULTILINE);
  private static final Pattern DEFINED_TOKEN =
      Pattern.compile("(--[\\w-]+): light-dark\\((#\\w+), (#\\w+)\\)");
  private static final Pattern SHADOW_SELECTOR =
      Pattern.compile("([^{}]+)\\{[^{}]*\\bbox-shadow\\b", Pattern.MULTILINE);

  @Test
  void designNamesTheCssPalette() throws IOException {
    String design = Files.readString(Path.of("../docs/rules/design.md"));
    String css = Files.readString(BOARD.resolve("app.css"));
    List<String> defined = new ArrayList<>();
    Matcher token = DEFINED_TOKEN.matcher(css);
    while (token.find()) {
      defined.add(token.group(1) + " " + token.group(2) + " " + token.group(3));
    }
    List<String> documented = new ArrayList<>();
    Matcher named = DOCUMENTED_TOKEN.matcher(design);
    while (named.find()) {
      documented.add(named.group(1) + " " + named.group(2) + " " + named.group(3));
    }

    assertThat(documented).hasSizeGreaterThanOrEqualTo(7).isSubsetOf(defined);
  }

  @Test
  void noRuleMixesAgentAndAccent() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css")).replaceAll("(?s)/\\*.*?\\*/", "");

    List<String> both =
        Stream.of(css.split("}"))
            .filter(rule -> rule.contains("var(--agent)") && rule.contains("var(--accent)"))
            .map(String::trim)
            .toList();

    assertThat(both).isEmpty();
  }

  @Test
  void shadowLiftsOnlyNamedThings() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css")).replaceAll("(?s)/\\*.*?\\*/", "");

    List<String> shadowed =
        SHADOW_SELECTOR
            .matcher(css)
            .results()
            .map(rule -> rule.group(1).trim().replaceAll("\\s+", " "))
            .toList();

    assertThat(shadowed)
        .containsExactlyInAnyOrder(
            "#launch-dialog, #gear-dialog, #settings-dialog, #project-dialog",
            "#report",
            "#reports",
            "#show-log",
            "#tip",
            ".toast, .toast:hover:not(:disabled)",
            ".primary.again",
            ".badge.stop");
  }

  @Test
  void textStaysSelectable() throws IOException {
    List<String> blocking = new ArrayList<>();
    List<Path> sheets;
    try (Stream<Path> files = Files.walk(BOARD)) {
      sheets =
          files
              .filter(file -> file.toString().endsWith(".css"))
              .filter(file -> !file.toString().contains("/vendor/"))
              .filter(file -> !file.toString().contains("/node_modules/"))
              .toList();
    }
    for (Path sheet : sheets) {
      if (Pattern.compile("user-select:\\s*none").matcher(Files.readString(sheet)).find()) {
        blocking.add(sheet.toString());
      }
    }

    assertThat(blocking).isEmpty();
  }

  @Test
  void staleBoardHalfOpacity() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css"));

    assertThat(css)
        .containsPattern("\\.stale #board,\\n\\.stale #phases,[^{]*\\{\\n  opacity: 0\\.5;");
  }

  @Test
  void dialogPadding16And14() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css"));

    assertThat(css).containsPattern("dialog form \\{[^}]*padding: 0 16px 14px;");
  }

  @Test
  void reportDialogRadius10() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css"));

    assertThat(css)
        .containsPattern(
            "#report \\{\\n  border: 1px solid var\\(--line\\);\\n  border-radius: 10px;");
  }

  @Test
  void withheldVerbDashedMuted() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css"));

    assertThat(css)
        .containsPattern(
            "\\.actions \\.withheld \\{\\n  border-style: dashed;\\n  color: var\\(--muted\\);");
  }

  @Test
  void styleBookRulesStayOutOfAppCss() throws IOException {
    String css = Files.readString(BOARD.resolve("app.css"));

    assertThat(css)
        .doesNotContain("#styleguide")
        .doesNotContain("figure")
        .doesNotContain(".theme[");
  }
}
