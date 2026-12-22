package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class TechnologySourcesTest {

  private static final Path PAGE = Path.of("../docs/technology-sources.md");

  @Test
  void everyPrerequisiteAndDirectPluginHasRow() {
    List<TechnologySources.Row> rows = TechnologySources.rows(PAGE);

    List<String> unsourced =
        Stream.concat(
                TechnologySources.prerequisiteNames(Path.of("../docs/installation.md")).stream(),
                TechnologySources.pluginAliases(Path.of("gradle/libs.versions.toml")).stream())
            .filter(name -> rows.stream().noneMatch(row -> row.names(name)))
            .toList();

    assertThat(unsourced).isEmpty();
  }

  @Test
  void everyRowNamesSourceVersionAndDate() {
    List<String> incomplete =
        TechnologySources.rows(PAGE).stream()
            .filter(row -> !row.isComplete())
            .map(TechnologySources.Row::technology)
            .toList();

    assertThat(incomplete).isEmpty();
  }
}
