package dev.jagt.orchestrator;

import static dev.jagt.orchestrator.DocFiles.specs;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DocLinksTest {

  private static final Pattern ANCHORED_LINK =
      Pattern.compile("]\\(([^)\\s#]*)#([^)\\s]+)[^)]*\\)");

  @Test
  void everyRelativeLinkOfEveryTrackedPageReachesFile() {
    List<String> broken =
        TrackedSources.ending(".md").stream()
            .flatMap(document ->
                DocText.relativeLinkTargets(document).stream()
                    .filter(target -> !Files.exists(document.resolveSibling(target)))
                    .map(target -> document + " -> " + target))
            .toList();

    assertThat(broken).isEmpty();
  }

  @Test
  void everyDocumentIsReachedFromAgentsByLinks() {
    List<String> unreached =
        DocReachability.unreachedFrom(
            Path.of("../AGENTS.md"), Path.of("src/test/resources/unlinked-documents.txt"));

    assertThat(unreached).isEmpty();
  }

  @Test
  void everyAnchoredLinkReachesHeading() {
    List<String> broken =
        DocFiles.documents().stream()
            .flatMap(document ->
                ANCHORED_LINK
                    .matcher(DocText.withoutCodeBlocks(document))
                    .results()
                    .map(link -> Map.entry(document, link)))
            .filter(found -> !found.getValue().group(1).matches("[a-z]+:.*"))
            .filter(found ->
                !DocText.headingSlugs(
                        found
                            .getKey()
                            .resolveSibling(
                                found.getValue().group(1).isEmpty()
                                    ? found.getKey().getFileName().toString()
                                    : found.getValue().group(1)))
                    .contains(found.getValue().group(2)))
            .map(found ->
                found.getKey()
                    + " -> "
                    + found.getValue().group(1)
                    + "#"
                    + found.getValue().group(2))
            .toList();

    assertThat(broken).isEmpty();
  }

  @Test
  void decisionIndexListsEveryRecordAndNothingElse() {
    Path directory = Path.of("../docs/decisions");
    List<String> records =
        DocFiles.namesIn(directory).stream()
            .filter(name -> name.matches("\\d{4}-.*"))
            .sorted()
            .toList();
    List<String> indexed =
        Stream.of(
                "index-0001-0099.md",
                "index-0100-0199.md",
                "index-0200-0299.md",
                "index-0300-0399.md")
            .flatMap(page ->
                Pattern.compile("]\\((\\d{4}-[^)#]*\\.md)")
                    .matcher(DocText.withoutCodeBlocks(directory.resolve(page)))
                    .results()
                    .map(link -> link.group(1)))
            .sorted()
            .toList();

    assertThat(indexed).isEqualTo(records);
  }

  @Test
  void noOpenChangeSitsOnMain() throws IOException {
    try (Stream<Path> changes = Files.list(Path.of("../openspec/changes"))) {
      assertThat(
              changes
                  .map(path -> path.getFileName().toString())
                  .filter(name -> !"archive".equals(name)))
          .isEmpty();
    }
  }

  @Test
  void everyRuleHasPathScopedPointer() {
    assertThat(DocFiles.namesIn(Path.of("../.claude/rules")))
        .containsAll(DocFiles.namesIn(Path.of("../docs/rules")));
  }

  @Test
  void everyPointerNamesRuleOrSpec() {
    List<String> sources =
        Stream.concat(
                DocFiles.namesIn(Path.of("../docs/rules")).stream(),
                specs().stream()
                    .map(spec -> Objects.requireNonNull(spec.getParent()).getFileName() + ".md"))
            .toList();

    assertThat(DocFiles.namesIn(Path.of("../.claude/rules"))).isSubsetOf(sources);
  }

  @Test
  void everySpecHasPathScopedPointerOrExemption() {
    assertThat(
            RulePointers.specsWithoutPointer(Path.of("src/test/resources/pointerless-specs.txt")))
        .isEmpty();
  }

  @Test
  void everyPointerGlobMatchesTrackedFile() {
    List<String> tracked = DocFiles.trackedFiles();
    List<String> dead =
        DocFiles.markdownIn(Path.of("../.claude/rules")).stream()
            .flatMap(pointer ->
                RulePointers.pointerGlobs(pointer).stream()
                    .filter(glob -> !RulePointers.matchesAnyFile(glob, tracked))
                    .map(glob -> pointer.getFileName() + " -> " + glob))
            .toList();

    assertThat(dead).isEmpty();
  }

  @Test
  void everyPointerLinksOnlyItsOwnSpec() {
    List<String> foreign =
        DocFiles.markdownIn(Path.of("../.claude/rules")).stream()
            .flatMap(pointer -> RulePointers.foreignSpecLinks(pointer).stream())
            .toList();

    assertThat(foreign).isEmpty();
  }
}
