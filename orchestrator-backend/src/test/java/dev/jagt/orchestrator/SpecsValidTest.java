package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpecsValidTest {

  @Test
  void everySpecAndOpenChangeValidatesStrict() {
    assertThat(SpecsValid.problems()).isEmpty();
  }

  @Nested
  class CliVersion {
    @Test
    void readsTheMinimumFromTheOpenSpecRowOfTheTechnologySources() {
      String sources =
          """
          | Gradle | https://gradle.org | 9.1.0 | 2026-12-01 |
          | OpenSpec | https://github.com/Fission-AI/OpenSpec | 2.4.2, `openspec --version` | 2026-12-22 |
          """;

      assertThat(SpecsValid.minimum(sources)).isEqualTo("2.4.2");
    }

    @ParameterizedTest
    @CsvSource({
      "2.4.1, true",
      "1.16.1, true",
      "2.3.9, true",
      "2.4, true",
      "not a version, true",
      "2.4.2, false",
      "v2.5.0, false",
      "3.0.0, false"
    })
    void isOlderThanTheMinimumUnlessItReachesIt(String reported, boolean older) {
      assertThat(SpecsValid.olderThan(reported, "2.4.2")).isEqualTo(older);
    }

    @Test
    void refusalNamesTheInstallCommandAndTheMinimumWhereNoCliIsInstalled() {
      assertThat(SpecsValid.installRefusal(Optional.empty(), "2.4.2"))
          .contains(
              "is not installed", "needs 2.4.2 or newer", "npm i -g @fission-ai/openspec@2.4.2");
    }

    @Test
    void refusalNamesWhatAnOlderCliReported() {
      assertThat(SpecsValid.installRefusal(Optional.of("2.4.1\n"), "2.4.2"))
          .contains("reports `2.4.1`", "npm i -g @fission-ai/openspec@2.4.2");
    }
  }

  @Nested
  class ValidatorAnswer {
    @Test
    void namesEachInvalidItemWithItsTypeIdAndIssue() {
      String json =
          """
          {"items":[
          {"id":"board","type":"spec","valid":false,"issues":[{"level":"WARNING","path":"requirements[1]","message":"too long"}]},
          {"id":"abc-42","type":"change","valid":false,"issues":[{"level":"ERROR","path":"file","message":"no delta"}]},
          {"id":"git","type":"spec","valid":true,"issues":[]}]}
          """;

      assertThat(SpecsValid.invalidItems(json))
          .containsExactly(
              "spec board: WARNING requirements[1]: too long",
              "change abc-42: ERROR file: no delta");
    }

    @Test
    void passesWhereEveryItemIsValid() {
      assertThat(
              SpecsValid.invalidItems(
                  "{\"items\":[{\"id\":\"git\",\"type\":\"spec\",\"valid\":true,\"issues\":[]}]}"))
          .isEmpty();
    }

    @Test
    void namesTheOutputWhereTheCliAnswersNoJson() {
      assertThat(SpecsValid.invalidItems("boom"))
          .containsExactly("openspec validate answered no JSON: boom");
    }
  }
}
