package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SpecIndexTest {

  private static final Pattern ROW =
      Pattern.compile("(?m)^\\| \\[([^\\]]+)\\]\\(([^)]+)\\) \\| (.*) \\|$");

  @Test
  void theIndexListsEveryCapabilityOnceWithItsOwnPurpose() {
    List<String> rows =
        ROW.matcher(DocFiles.read(Path.of("../openspec/specs/README.md")))
            .results()
            .map(row -> row.group(2) + " | " + row.group(1) + " | " + row.group(3))
            .sorted()
            .toList();

    List<String> capabilities =
        DocFiles.specDirectories().stream()
            .map(name ->
                name
                    + "/spec.md | "
                    + name
                    + " | "
                    + DocFiles.purpose(Path.of("../openspec/specs", name, "spec.md")))
            .sorted()
            .toList();

    assertThat(rows).isEqualTo(capabilities);
  }
}
