package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

class CiStepTwinsFitnessTest {

  private static final String CI_LOCAL = "jobs=${*:-test heavy audit}\n";
  private static final String TWINS =
      "audit) echo './gradlew --no-daemon gateScan'\nsafe-scan.sh\n";

  @Test
  void namesTheSuiteStepGradleStepAndScriptStepWithNoTwin() {
    Map<String, Object> parsed =
        new Yaml()
            .load(
                """
                jobs:
                  one:
                    steps:
                      - run: scripts/linux-suite.sh stand
                      - run: ./gradlew --no-daemon -q gateOther -Pa=b
                      - run: orchestrator-backend/scripts/odd-scan.sh x
                """);

    assertThat(CiStepTwinsFitness.untwinned(parsed, CI_LOCAL, TWINS))
        .containsExactly("one stand", "one gateOther", "one odd-scan.sh");
  }

  @Test
  void countsNoStepWithTwinNoMainOnlyJobAndNoStepThatRunsNoCheck() {
    Map<String, Object> parsed =
        new Yaml()
            .load(
                """
                jobs:
                  one:
                    steps:
                      - run: scripts/linux-suite.sh test
                      - run: ./gradlew --no-daemon gateScan -Paudit.base="$B"
                      - run: scripts/safe-scan.sh
                      - run: echo "$TOKEN" | docker login
                      - uses: actions/checkout@v7
                  release:
                    if: github.event_name == 'push' && github.ref == 'refs/heads/main'
                    steps:
                      - run: ./gradlew --no-daemon gateRelease
                """);

    assertThat(CiStepTwinsFitness.untwinned(parsed, CI_LOCAL, TWINS)).isEmpty();
  }
}
