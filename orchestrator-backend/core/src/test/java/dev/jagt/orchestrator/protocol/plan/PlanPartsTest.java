package dev.jagt.orchestrator.protocol.plan;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.plan.PlanParts.Part;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlanPartsTest {

  private static final List<String> PROJECTS = List.of("api", "web");

  @Test
  void readsPartsWithTheirWaits() {
    String plan =
        """
        ## Parts
        - [p1] api: the endpoint
        - [p2] web: the page (after: p1)
        - [p3] web: the docs (after: p1, p2)
        """;

    List<Part> parts = PlanParts.partsIn(plan);

    assertThat(parts)
        .containsExactly(
            new Part("p1", "api", "the endpoint", List.of()),
            new Part("p2", "web", "the page", List.of("p1")),
            new Part("p3", "web", "the docs", List.of("p1", "p2")));
    assertThat(PlanParts.violationsIn(plan, PROJECTS)).isEmpty();
  }

  @Test
  void holdsNoPartWhenPlanHasNoSection() {
    String plan = "## Repositories\n- [changed] api\n";

    assertThat(PlanParts.partsIn(plan)).isEmpty();
    assertThat(PlanParts.violationsIn(plan, PROJECTS)).isEmpty();
  }

  @Test
  void readsOnlyItemsBeforeContractHeadings() {
    String plan =
        "## Parts\n- [p1] api: the endpoint\n### p1\n- the contract is a JSON list\n## Next\n";

    assertThat(PlanParts.partsIn(plan)).extracting(Part::id).containsExactly("p1");
    assertThat(PlanParts.violationsIn(plan, PROJECTS)).isEmpty();
  }

  @Test
  void refusesPartNamingRepositoryTheTaskLacks() {
    List<Violation> violations =
        PlanParts.violationsIn("## Parts\n- [p1] docs: the guide\n", PROJECTS);

    assertThat(violations).singleElement().asString().contains("p1").contains("docs");
  }

  @Test
  void refusesPartWaitingForNoPart() {
    List<Violation> violations =
        PlanParts.violationsIn("## Parts\n- [p1] api: the endpoint (after: p9)\n", PROJECTS);

    assertThat(violations).singleElement().asString().contains("p1").contains("p9");
  }

  @Test
  void refusesTwoPartsWithOneId() {
    List<Violation> violations =
        PlanParts.violationsIn("## Parts\n- [p1] api: one\n- [p1] web: two\n", PROJECTS);

    assertThat(violations).singleElement().asString().contains("p1").contains("repeats");
  }

  @Test
  void refusesPartsWaitingInCycleNamingBoth() {
    String plan = "## Parts\n- [p1] api: one (after: p2)\n- [p2] web: two (after: p1)\n";

    List<Violation> violations = PlanParts.violationsIn(plan, PROJECTS);

    assertThat(violations).hasSize(2);
    assertThat(violations.get(0).toString()).contains("p1");
    assertThat(violations.get(1).toString()).contains("p2");
  }

  @Test
  void namesOnlyCycleMembersNotPartWaitingForCycle() {
    String plan =
        """
        ## Parts
        - [p1] api: one (after: p2)
        - [p2] web: two (after: p1)
        - [p3] web: three (after: p1)
        """;

    List<Violation> violations = PlanParts.violationsIn(plan, PROJECTS);

    assertThat(violations).hasSize(2).noneMatch(violation -> violation.toString().contains("p3"));
  }

  @Test
  void refusesPartWaitingForItself() {
    List<Violation> violations =
        PlanParts.violationsIn("## Parts\n- [p1] api: one (after: p1)\n", PROJECTS);

    assertThat(violations).singleElement().asString().contains("p1");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "- the endpoint",
        "- [p1] the endpoint",
        "- [] api: the endpoint",
        "- [p1] api:",
        "- [p1] api: the endpoint (after: )"
      })
  void refusesItemThatIsNoPart(String item) {
    List<Violation> violations = PlanParts.violationsIn("## Parts\n" + item + "\n", PROJECTS);

    assertThat(violations).isNotEmpty().first().asString().contains(item);
  }
}
