package dev.jagt.orchestrator.stand.realwork;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpecTitlesTest {

  @Test
  void holdsRequirementWhoseTitleTheCapabilitysSpecCarries(@TempDir Path specs) throws IOException {
    Files.createDirectories(specs.resolve("attention"));
    Files.writeString(
        specs.resolve("attention/spec.md"),
        "# attention\n\n### Requirement: A question is reported first\nA session SHALL ask.\n");

    Owed owed = new Owed("attention", "A question is reported first");

    boolean held = new SpecTitles(specs).holds(owed);

    assertThat(held).isTrue();
  }

  @Test
  void holdsNoRequirementNamedByPartOfItsTitle(@TempDir Path specs) throws IOException {
    Files.createDirectories(specs.resolve("attention"));
    Files.writeString(
        specs.resolve("attention/spec.md"), "### Requirement: A question is reported first\n");

    boolean held = new SpecTitles(specs).holds(new Owed("attention", "A question is reported"));

    assertThat(held).isFalse();
  }

  @Test
  void holdsNoRequirementOfCapabilityWithoutSpec(@TempDir Path specs) throws IOException {
    Files.createDirectories(specs.resolve("attention"));
    Files.writeString(
        specs.resolve("attention/spec.md"), "### Requirement: A question is reported first\n");

    boolean held = new SpecTitles(specs).holds(new Owed("review", "A question is reported first"));

    assertThat(held).isFalse();
  }
}
