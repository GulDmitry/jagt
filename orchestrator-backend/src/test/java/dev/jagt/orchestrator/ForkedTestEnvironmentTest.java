package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ForkedTestEnvironmentTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "GIT_DIR",
        "GIT_WORK_TREE",
        "GIT_COMMON_DIR",
        "GIT_INDEX_FILE",
        "GIT_OBJECT_DIRECTORY",
        "GIT_PREFIX"
      })
  @Tag("scenario:test-gates/a-suite-runs-inside-a-git-command")
  void aTestForkNamesNoRepositoryForItsGitCalls(String variable) {
    assertThat(System.getenv(variable)).isNull();
  }

  @Test
  @Tag("scenario:test-gates/a-suite-runs-inside-a-git-command")
  void aTestForkReadsNoGitConfigOutsideItsOwnRepository() {
    assertThat(System.getenv("GIT_CONFIG_GLOBAL")).isEqualTo("/dev/null");
    assertThat(System.getenv("GIT_CONFIG_NOSYSTEM")).isEqualTo("1");
  }
}
