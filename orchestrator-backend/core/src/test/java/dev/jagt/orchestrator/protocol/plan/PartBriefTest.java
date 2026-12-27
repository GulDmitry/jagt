package dev.jagt.orchestrator.protocol.plan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PartBriefTest {

  private static final String PLAN =
      """
      ## Parts
      - [p1] api: the endpoint
      - [p2] web: the page (after: p1)
      - [p3] docs: the guide

      ### p1
      POST /orders returns 201.

      ### p2
      The page lists orders.

      ### p3
      The guide names the endpoint.
      """;

  @Test
  void holdsItsSliceItsDetailAndTheContractOfTheOneItWaitsFor() {
    String brief = PartBrief.of(PLAN, "p2");

    assertThat(brief)
        .contains("Part p2 (web): the page")
        .contains("The page lists orders.")
        .contains("Contract from p1:\nPOST /orders returns 201.");
  }

  @Test
  void leavesOutTheDetailOfPartsItDoesNotWaitFor() {
    String brief = PartBrief.of(PLAN, "p2");

    assertThat(brief).doesNotContain("The guide names the endpoint.");
  }

  @Test
  void holdsNoContractWhereItWaitsForNone() {
    String brief = PartBrief.of(PLAN, "p1");

    assertThat(brief)
        .isEqualTo(
            """
            Part p1 (api): the endpoint
            Report every status of this part with part=p1.
            POST /orders returns 201.\
            """);
  }

  @Test
  void joinsEverySectionTheDetailOfOnePartIsSplitInto() {
    String plan =
        """
        ## Parts
        - [p1] api: the endpoint

        ### p1
        First contract line.

        ### p1
        Second contract line.

        ### p1
        Third contract line.
        """;

    assertThat(PartBrief.of(plan, "p1"))
        .endsWith("First contract line.\nSecond contract line.\nThird contract line.");
  }

  @Test
  void holdsNoBlankLineWhereNeitherPartHasDetail() {
    String plan =
        """
        ## Parts
        - [p1] api: the endpoint
        - [p2] web: the page (after: p1)
        """;

    assertThat(PartBrief.of(plan, "p2"))
        .isEqualTo(
            """
            Part p2 (web): the page
            Report every status of this part with part=p2.\
            """);
  }

  @Test
  void isEmptyWhereThePlanNamesNoSuchPart() {
    assertThat(PartBrief.of(PLAN, "p9")).isEmpty();
  }
}
