package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SpecLimitsTest {

  @Test
  void noRequirementTextPassesFiveHundredCharacters() {
    List<String> tooLong =
        DocFiles.specs().stream()
            .flatMap(spec ->
                DocText.requirementTexts(spec).entrySet().stream()
                    .filter(requirement -> requirement.getValue().length() > 500)
                    .map(requirement -> spec + " -> " + requirement.getKey()))
            .toList();

    assertThat(tooLong).isEmpty();
  }

  @Test
  void everyPurposeIsWrittenAndNotBrief() {
    List<String> unwritten =
        DocFiles.specs().stream()
            .filter(spec ->
                DocText.purpose(spec).length() < 50
                    || DocText.purpose(spec).matches("(?s)^(TBD|TODO)\\b.*")
                    || DocText.purpose(spec).contains("Update Purpose after archive."))
            .map(Object::toString)
            .toList();

    assertThat(unwritten).isEmpty();
  }

  @Test
  void everyPurposeIsOneLineOfAtMost160CharactersWithNoLink() {
    List<String> misshapen =
        DocFiles.specs().stream()
            .filter(spec ->
                DocText.purpose(spec).length() > 160
                    || DocText.purpose(spec).contains("\n")
                    || DocText.purpose(spec).contains("]("))
            .map(Object::toString)
            .toList();

    assertThat(misshapen).isEmpty();
  }
}
