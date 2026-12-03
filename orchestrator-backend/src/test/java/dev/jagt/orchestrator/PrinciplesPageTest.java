package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class PrinciplesPageTest {

  @Test
  void everyPrincipleIsReachedFromThePrinciplesPage() {
    String page = DocFiles.read(Path.of("../docs/principles.md"));

    List<String> unreached =
        DocFiles.headingSlugs(Path.of("../openspec/specs/principles/spec.md")).stream()
            .filter(slug -> slug.startsWith("requirement-"))
            .filter(slug -> !page.contains("](../openspec/specs/principles/spec.md#" + slug + ")"))
            .toList();

    assertThat(unreached).isEmpty();
  }
}
