package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class DocsOpenedTest {

  private static final Path CLONE = Path.of("/tmp/docs-clone-1");

  @Test
  void readOfFileInCloneIsOpenedByItsRelativePath() {
    String stream =
        """
        {"type":"system","subtype":"init"}
        {"type":"assistant","message":{"content":[{"type":"tool_use","name":"Read","input":{"file_path":"/tmp/docs-clone-1/openspec/specs/git/spec.md"}}]}}
        """;

    assertThat(DocsOpened.in(stream, CLONE).paths()).containsExactly("openspec/specs/git/spec.md");
  }

  @Test
  void aSearchIsNotAnOpenedFile() {
    String stream =
        """
        {"type":"assistant","message":{"content":[{"type":"tool_use","name":"Grep","input":{"file_path":"/tmp/docs-clone-1/AGENTS.md"}}]}}
        """;

    assertThat(DocsOpened.in(stream, CLONE).paths()).isEmpty();
  }

  @Test
  void aFileOutsideTheCloneIsNotOpened() {
    String stream =
        """
        {"type":"assistant","message":{"content":[{"type":"tool_use","name":"Read","input":{"file_path":"/tmp/docs-clone-10/AGENTS.md"}}]}}
        """;

    assertThat(DocsOpened.in(stream, CLONE).paths()).isEmpty();
  }

  @Test
  void aLineThatIsNotJsonIsSkipped() {
    String stream =
        """
        warning: something
        {"type":"assistant","message":{"content":[{"type":"text","text":"ready"}]}}
        """;

    assertThat(DocsOpened.in(stream, CLONE).paths()).isEmpty();
  }
}
