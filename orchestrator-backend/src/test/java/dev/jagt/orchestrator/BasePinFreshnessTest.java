package dev.jagt.orchestrator;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BasePinFreshnessTest {

  @ParameterizedTest
  @Tag("scenario:engineering/a-pin-is-dropped-or-left-stale")
  @CsvSource({
    "Dockerfile, jagt-base:base@sha256",
    "orchestrator-backend/build-logic/src/main/groovy/jagt.stand.gradle,"
        + " jagt-stand-base:base@sha256",
    ".github/workflows/ci.yml, jagt-ci:base@sha256"
  })
  void pinnedDigestIsRepinnedAfterTheLastChangeOfItsRecipe(String pinFile, String pinText)
      throws IOException, InterruptedException {
    String script =
        "recipe=$(git log -1 --format=%H -- base orchestrator-backend/scripts/linux-test-deps.sh);"
            + " pin=$(git log -1 --format=%H -G\"$1\" -- \"$2\");"
            + " git merge-base --is-ancestor \"$recipe\" \"$pin\"";
    Process check =
        new ProcessBuilder("sh", "-c", script, "sh", pinText, pinFile)
            .directory(Path.of("..").toFile())
            .redirectErrorStream(true)
            .start();
    String output = new String(check.getInputStream().readAllBytes(), UTF_8);

    assertThat(check.waitFor())
        .as("base/ or linux-test-deps.sh changed after the last repin of %s: %s", pinFile, output)
        .isZero();
  }
}
