package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RepositoryPathLiteralsTest {

  @Test
  void everyRepositoryPathLiteralOfTrackedCodeReachesFile() {
    List<String> broken =
        TrackedSources.ending(".java", ".groovy", ".gradle").stream()
            .flatMap(source ->
                DocText.unreachedRepositoryPaths(source).stream()
                    .map(target -> source + " -> " + target))
            .toList();

    assertThat(broken).isEmpty();
  }
}
