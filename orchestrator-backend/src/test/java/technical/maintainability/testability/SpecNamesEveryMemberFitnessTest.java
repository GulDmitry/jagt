package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SpecNamesEveryMemberFitnessTest {

  private static final Map<String, List<String>> KINDS =
      Map.of("CallKind", List.of("READ", "WRITE", "ROUTE", "FRESH_START"));

  @Test
  void passesAnEnumOneSpecListsWhole() {
    Map<String, String> specs = Map.of("cost", "`READ`, `WRITE`, `ROUTE` and `FRESH_START`.");

    assertThat(SpecNamesEveryMemberFitness.unnamed(KINDS, specs)).isEmpty();
  }

  @Test
  void namesTheMemberNoSpecWrites() {
    Map<String, String> specs = Map.of("cost", "`READ`, `WRITE` and `ROUTE`.");

    assertThat(SpecNamesEveryMemberFitness.unnamed(KINDS, specs))
        .containsExactly("CallKind is listed whole in no spec; closest cost lacks FRESH_START");
  }

  @Test
  void passesAnEnumWhoseWholeListSitsInAnotherSpec() {
    Map<String, String> specs =
        Map.of(
            "cost", "`READ`, `WRITE` and `ROUTE`.",
            "stats", "`READ`, `WRITE`, `ROUTE` and `FRESH_START`.");

    assertThat(SpecNamesEveryMemberFitness.unnamed(KINDS, specs)).isEmpty();
  }

  @Test
  void leavesSpecNamingTwoMembersAlone() {
    Map<String, String> specs = Map.of("cost", "`READ` and `WRITE`.");

    assertThat(SpecNamesEveryMemberFitness.unnamed(KINDS, specs)).isEmpty();
  }

  @Test
  void countsMemberWrittenAsWords() {
    Map<String, String> specs =
        Map.of("cost", "`READ`, `WRITE`, `ROUTE`, and a fresh start counts too.");

    assertThat(SpecNamesEveryMemberFitness.unnamed(KINDS, specs)).isEmpty();
  }

  @Test
  void doesNotCountMemberOnlyInsideLongerWord() {
    Map<String, String> specs = Map.of("cost", "`READ`, `WRITE`, `ROUTE`; the ROUTES table.");
    Map<String, List<String>> kinds = Map.of("CallKind", List.of("READ", "WRITE", "ROUTE", "ROUT"));

    assertThat(SpecNamesEveryMemberFitness.unnamed(kinds, specs))
        .containsExactly("CallKind is listed whole in no spec; closest cost lacks ROUT");
  }
}
