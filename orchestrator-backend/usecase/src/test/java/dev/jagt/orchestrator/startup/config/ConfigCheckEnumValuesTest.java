package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Problem;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigCheckEnumValuesTest {

  @TempDir private Path root;

  @Tag("scenario:config-keys/an-empty-enum-value")
  @Tag("scenario:config-keys/an-unknown-enum-value")
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      textBlock =
          """
          kinds: [ "" ]          | is empty
          kinds: [ ~ ]           | is empty
          kinds: [ review-swep ] | is 'review-swep'
          """)
  void refusesEnumValueNamingNoConstantNamingItsKeyAndTheConstants(String written, String shown)
      throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"), "orchestrator:\n  assistant:\n    local:\n      " + written);

    assertThat(new ConfigCheckWorldModel(root).check().problems())
        .anySatisfy(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.assistant.local.kinds[0]");
          assertThat(problem.text()).contains(shown, "review-sweep", "command-map");
        });
  }

  @Test
  void namesEmptyEnumValueBesideFileThatDoesNotBind() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  projects: 5\n  assistant:\n    local:\n      kinds: [\"\"]\n");

    assertThat(new ConfigCheckWorldModel(root).check().problems())
        .extracting(Problem::key)
        .containsExactlyInAnyOrder(
            "orchestrator.assistant.local.kinds[0]", "orchestrator.config-file");
  }

  @Test
  void takesEnumValueInAnyCaseAndSeparator() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  assistant:\n    local:\n      kinds: [COMMAND_MAP, review-sweep]\n");

    assertThat(new ConfigCheckWorldModel(root).check().problems()).isEmpty();
  }
}
