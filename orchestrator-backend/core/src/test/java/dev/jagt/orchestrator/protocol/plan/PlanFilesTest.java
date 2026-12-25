package dev.jagt.orchestrator.protocol.plan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PlanFilesTest {

  @Test
  @Tag("scenario:protocol/a-plan-lists-its-files")
  void readsEachItemOfTheFilesSectionAsOnePathWhateverFollowsIt() {
    String plan =
        """
        ## Files
        - src/Status.java — the new field
        - `src/StatusTest.java`
        - docs/
        """;

    assertThat(PlanFiles.of(plan).paths())
        .containsExactly("src/Status.java", "src/StatusTest.java", "docs/");
  }

  @Test
  @Tag("scenario:protocol/a-plan-with-no-files-section")
  void listsNoFilesWhereThePlanHasNoFilesSection() {
    String plan =
        """
        ## Acceptance criteria
        - [here] the list shows the status
        """;

    assertThat(PlanFiles.of(plan).listed()).isFalse();
  }

  @Test
  @Tag("scenario:protocol/a-plan-lists-its-files")
  void readsOnlyTheFilesSectionInsideItsDetailsBlock() {
    String plan =
        """
        ## Acceptance criteria
        - [here] the list shows the status

        <details>
        <summary>Files</summary>

        ## Files
        - src/Status.java

        </details>
        """;

    assertThat(PlanFiles.of(plan).paths()).containsExactly("src/Status.java");
  }

  @Test
  @Tag("scenario:protocol/a-plan-lists-its-files")
  void coversThePathItNamesAndEveryPathUnderTheFolderItNames() {
    PlanFiles.Read read = PlanFiles.of("## Files\n- src/Status.java\n- docs/\n");

    assertThat(read.covers("src/Status.java")).isTrue();
    assertThat(read.covers("docs/rules/style.md")).isTrue();
    assertThat(read.covers("src/StatusTest.java")).isFalse();
    assertThat(read.covers("docs")).isFalse();
  }
}
