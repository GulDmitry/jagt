package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoleTableTest {

  private static final String BRIEF =
      """
      | role | the question it asks | unless |
      |------|----------------------|--------|
      | architect | is the architecture held | |
      | developer | is the code right | code-reviewer |
      """;

  @Test
  void readsTheUnlessColumnOfEachRow() {
    assertThat(RoleTable.roles(BRIEF, ""))
        .extracting(PanelRole::name, PanelRole::unless)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("architect", ""),
            org.assertj.core.groups.Tuple.tuple("developer", "code-reviewer"));
  }

  @Test
  void readsTheRoundByTheAuthorsRolesWhereTheMastersBriefNamesNone() {
    String authorBrief =
        """
        | role | the question it asks |
        |------|----------------------|
        | developer | is the code right |
        """;

    assertThat(RoleTable.roles("# Brief\n\nJudge hard.\n", authorBrief))
        .extracting(PanelRole::name)
        .containsExactly("developer");
  }

  @Test
  void readsTheBriefsRoleTableInPlaceOfTheAuthorsRoles() {
    String brief =
        """
        | role | the question it asks |
        |------|----------------------|
        | chaplain | should this exist at all |
        """;
    String authorBrief =
        """
        | role | the question it asks |
        |------|----------------------|
        | developer | is the code right |
        """;

    assertThat(RoleTable.roles(brief, authorBrief))
        .extracting(PanelRole::name)
        .containsExactly("chaplain");
  }

  @Test
  void readsEveryRowOfTheBriefsRoleTableAsItsOwnReviewer() {
    String brief =
        """
        # Brief

        | role | the question it asks |
        |------|----------------------|
        | chaplain | should this exist at all |
        | QA | is it tested right |

        Afterwards.
        """;

    assertThat(RoleTable.roles(brief, ""))
        .extracting(PanelRole::name)
        .containsExactly("chaplain", "QA");
  }

  @Test
  void readsRoleWithTheModelItsRowNames() {
    String brief =
        """
        | role | the question it asks | model |
        |------|----------------------|-------|
        | architect | is the architecture held | opus |
        | QA | is it tested right | |
        """;

    assertThat(RoleTable.roles(brief, ""))
        .extracting(role -> role.modelOr("sonnet"))
        .containsExactly("opus", "sonnet");
  }

  @Test
  void readsTheModelAndTheAppliesGlobsByTheirColumnsNamesInAnyOrder() {
    String brief =
        """
        | role | the question it asks | applies | model |
        |------|----------------------|---------|-------|
        | designer | is the ideology intact | `static/**`, docs/{rules,usage}.md | opus |
        """;

    assertThat(RoleTable.roles(brief, ""))
        .containsExactly(
            new PanelRole(
                "designer",
                "is the ideology intact",
                "opus",
                List.of("static/**", "docs/{rules,usage}.md"),
                ""));
  }

  @Test
  void readsNoModelFromTheQuestionColumnWhateverItsHeaderIsCalled() {
    String brief =
        """
        | role | model |
        |------|-------|
        | architect | opus |
        """;

    assertThat(RoleTable.roles(brief, ""))
        .extracting(role -> role.modelOr("sonnet"))
        .containsExactly("sonnet");
  }

  @Test
  void readsNoModelFromRowShorterThanTheHeader() {
    String brief =
        """
        | role | the question it asks | model |
        |------|----------------------|-------|
        | architect | is the architecture held |
        """;

    assertThat(RoleTable.roles(brief, ""))
        .extracting(role -> role.modelOr("sonnet"))
        .containsExactly("sonnet");
  }
}
