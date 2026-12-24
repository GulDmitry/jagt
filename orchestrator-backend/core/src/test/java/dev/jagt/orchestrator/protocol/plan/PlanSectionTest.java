package dev.jagt.orchestrator.protocol.plan;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:board-diff/blocks-inside-a-section")
class PlanSectionTest {

  @Test
  void readsCriteriaInsideDetailsSectionAsOutsideOne() {
    String plan =
        """
        <details>
        <summary>Criteria</summary>

        ## Acceptance criteria
        - [here] the list shows the status

        </details>
        """;

    assertThat(PlanCriteria.violationsIn(plan)).isEmpty();
  }

  @Test
  void keepsListInsideDetailsSectionOutOfTheCriteriaAbove() {
    String plan =
        """
        ## Acceptance criteria
        - [here] the list shows the status

        <details>
        <summary>Files to create</summary>

        - src/Status.java

        </details>
        """;

    assertThat(PlanCriteria.violationsIn(plan)).isEmpty();
  }

  @Test
  void readsRepositoriesInsideDetailsSectionAsOutsideOne() {
    String plan =
        """
        <details>
        <summary>Repositories</summary>

        ## Repositories
        - [changed] api
        - [unaffected: only the API changes] web

        </details>
        """;

    assertThat(PlanRepositories.violationsIn(plan, List.of("api", "web"))).isEmpty();
    assertThat(PlanRepositories.changedIn(plan)).containsExactly("api");
  }

  @Test
  void readsTheProbesBlockInsideDetailsSectionAsOutsideOne() {
    String plan =
        """
        <details>
        <summary>Probes</summary>

        ```probes
        command ./gradlew test
        ```

        </details>
        """;

    PlanProbes.Read read = PlanProbes.of(plan);

    assertThat(read.violations()).isEmpty();
    assertThat(read.probes()).hasSize(1);
    assertThat(read.probes().getFirst().words()).containsExactly("./gradlew", "test");
  }
}
