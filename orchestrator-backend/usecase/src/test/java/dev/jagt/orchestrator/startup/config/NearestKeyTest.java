package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NearestKeyTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          basebranch | baseBranch
          abc        | abd
          abcdef     | abcd
          mdoe       | mode
          modle      | model
          """)
  void namesTheKnownKeyWithinOneThirdOfTheLengthIgnoringCase(String written, String known) {
    assertThat(NearestKey.among(written, new TreeSet<>(List.of(known, "zzzzzzzzzz"))))
        .contains(known);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          abc      | axx
          abcdef   | ab
          zzzzzzzz | codeHost
          ab       | xy
          a        | abcdef
          """)
  void namesNothingBeyondOneThirdOfTheLength(String written, String known) {
    assertThat(NearestKey.among(written, new TreeSet<>(List.of(known)))).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', textBlock = "mdoe | mode")
  void prefersTheExactNameToItsSwappedTwin(String written, String swapped) {
    assertThat(NearestKey.among(written, new TreeSet<>(List.of(swapped, written))))
        .contains(written);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', textBlock = "ab | ac")
  void namesTheFirstOfTwoEquallyNearKeys(String written, String first) {
    assertThat(NearestKey.among(written, new TreeSet<>(List.of("ad", first))))
        .isEqualTo(Optional.of(first));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', textBlock = "ab | ")
  void namesNothingAmongNoKnownKeys(String written) {
    assertThat(NearestKey.among(written, new TreeSet<>())).isEmpty();
  }
}
