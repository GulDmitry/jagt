package dev.jagt.orchestrator.adapter.release;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

abstract class GithubReleaseFeedContractTest {

  static final String VERSION = "0.25.0";
  static final String JAR = "jar bytes";
  static final String SUMS = "sums";

  abstract ReleaseFeed publishing();

  abstract ReleaseFeed publishingNothing();

  abstract ReleaseFeed unreachable();

  @Test
  void namesTheVersionPublished() throws Exception {
    assertThat(publishing().latest()).isEqualTo(new Reading.Read<>(VERSION));
  }

  @Test
  void namesNoVersionWhenNothingIsPublished() throws Exception {
    assertThat(publishingNothing().latest()).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void writesTheJarOfTheReleaseWhereAsked(@TempDir Path dir) throws Exception {
    publishing().jar(VERSION, dir.resolve("a.jar"));

    assertThat(dir.resolve("a.jar")).hasContent(JAR);
  }

  @Test
  void writesTheChecksumsOfTheReleaseWhereAsked(@TempDir Path dir) throws Exception {
    publishing().checksums(VERSION, dir.resolve("a.sha256"));

    assertThat(dir.resolve("a.sha256")).hasContent(SUMS);
  }

  @Test
  void failsForTheJarOfAnUnpublishedRelease(@TempDir Path dir) {
    assertThatThrownBy(() -> publishing().jar("0.24.0", dir.resolve("a.jar")))
        .isInstanceOf(IOException.class);
  }

  @Test
  void isUnreadableWhenTheFeedCannotBeReached() {
    assertThat(unreachable().latest())
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.UNREACHED));
  }
}
