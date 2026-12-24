package dev.jagt.orchestrator.job.refine.proposal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProposalTest {

  private final Cluster cluster =
      new Cluster(
          "a",
          "other",
          List.of(new ClassedItem("a", "other", 1, "ABC-1", "stops", "s", "")),
          false,
          "");

  @Test
  @Tag("scenario:refine/a-home-is-chosen")
  void takesFirstHomeInTheOrderCheckRuleSkillBriefThatHasRow() {
    Map<String, List<String>> homes =
        Map.of("brief", List.of("roles/"), "rule", List.of("docs/rules/"));

    Optional<Proposal> proposal = Proposal.of(cluster, homes);

    assertThat(proposal).contains(new Proposal(cluster, "rule", List.of("docs/rules/")));
  }

  @Test
  @Tag("scenario:refine/no-home-has-a-row")
  void proposesNothingWhereNoHomeHasRow() {
    assertThat(Proposal.of(cluster, Map.of("rule", List.of()))).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-fix-does-not-hold")
  void takesTheArchitectureHomeWhereTheClassRecurredAfterItsFix() {
    Cluster recurred = new Cluster("a", "other", cluster.items(), true, "");
    Map<String, List<String>> homes =
        Map.of("check", List.of("fitness.yml"), "architecture", List.of("docs/decisions/"));

    assertThat(Proposal.of(recurred, homes))
        .contains(new Proposal(recurred, "architecture", List.of("docs/decisions/")));
  }
}
