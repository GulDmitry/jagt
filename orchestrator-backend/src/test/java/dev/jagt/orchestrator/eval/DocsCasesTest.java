package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class DocsCasesTest {

  private static final Path AGENTS = Path.of("..", "AGENTS.md");

  @Test
  void everyReadFirstRowHasExactlyOneCase() {
    List<String> rows = ReadFirstTable.in(AGENTS).stream().map(ReadFirstTable.Row::about).toList();

    assertThat(DocsCases.all()).extracting(DocsCase::row).containsExactlyInAnyOrderElementsOf(rows);
  }

  @ParameterizedTest
  @MethodSource("cases")
  void aCaseOpensOnlyFilesItsRowLinks(DocsCase docs) {
    ReadFirstTable.Row row =
        ReadFirstTable.in(AGENTS).stream()
            .filter(candidate -> candidate.about().equals(docs.row()))
            .findFirst()
            .orElseThrow();

    assertThat(row.files()).containsAll(docs.opens());
  }

  @ParameterizedTest
  @MethodSource("cases")
  void aTaskNamesNoFileItExpectsToBeOpened(DocsCase docs) {
    assertThat(docs.opens())
        .noneMatch(file -> docs.task().contains(Path.of(file).getFileName().toString()));
  }

  @Test
  void aCaseFileHoldsItsRowTaskAndExpectedFiles() {
    DocsCase parsed =
        DocsCases.parse(
            """
            case: a-verb
            row: "the board, a verb"
            task: Add a button.
            opens:
              - openspec/specs/board/spec.md
              - docs/rules/design.md
            """);

    assertThat(parsed)
        .isEqualTo(
            new DocsCase(
                "a-verb",
                "the board, a verb",
                "Add a button.",
                java.util.Set.of("openspec/specs/board/spec.md", "docs/rules/design.md")));
  }

  static List<DocsCase> cases() {
    return DocsCases.all();
  }
}
