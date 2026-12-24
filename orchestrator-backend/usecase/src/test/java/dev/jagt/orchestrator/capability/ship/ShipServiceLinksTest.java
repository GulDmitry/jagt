package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ShipServiceLinksTest {

  @Test
  void asksForRoundMessageAndNoNewRequestWhereOneIsAlreadyOpen() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", true, true, true, false)),
            false,
            "",
            "");

    assertThat(instruction)
        .contains("demo: /wt, merges into dev — its request is already open")
        .contains("STARTS with \"ABC-42\"");
  }

  @Test
  void asksForNoRequestAndOnlyPushFromRepositoryWithNoCodeHost() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", false, false, true, false)),
            false,
            "",
            "");

    assertThat(instruction)
        .contains(
            "demo: /wt, merges into dev — it has no code host: push the branch and open NO request")
        .contains("REVIEW_PENDING and no request URL")
        .doesNotContain("EXACTLY", "CI_POLLING");
  }

  @Test
  void asksForTheLinkOfTheHostedRepositoryAloneWhereTheOtherHasNoCodeHost() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(
                new ShipTarget("demo", "/wt", "dev", false, true, true, false),
                new ShipTarget("web", "/wt-web", "dev", false, false, true, false)),
            true,
            "",
            "");

    assertThat(instruction)
        .contains("reviewRequests={\"demo\": \"<its url>\"}")
        .contains("web: /wt-web, merges into dev — it has no code host");
  }

  @Test
  void asksForOneLinkBackFromTaskWithSingleRepository() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", false, true, true, false)),
            false,
            "",
            "");

    assertThat(instruction)
        .contains("CI_POLLING and reviewRequestUrl=<the url>")
        .doesNotContain("half-shipped");
  }

  @Test
  void asksForOneLinkPerProjectFromTaskSpanningRepositories() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(
                new ShipTarget("demo", "/wt", "dev", false, true, true, false),
                new ShipTarget("web", "/wt-web", "dev", false, true, true, false)),
            true,
            "",
            "");

    assertThat(instruction)
        .contains("reviewRequests={\"demo\": \"<its url>\", \"web\": \"<its url>\"}");
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void asksForCommitAloneAndNoUrlWhereJagtShipsTheRepository() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", false, true, true, true)),
            false,
            "",
            "");

    assertThat(instruction)
        .contains("Push nothing: jagt pushes the branch of this task.")
        .contains("demo: /wt, merges into dev — jagt pushes it and opens its request: commit only")
        .contains("CI_POLLING and no request URL")
        .doesNotContain("Push branch ABC-42", "EXACTLY");
  }
}
