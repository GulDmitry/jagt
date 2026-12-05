package dev.jagt.orchestrator.config.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalConfigCheckTest {

  @TempDir private Path dir;

  @Test
  void namesTheNewKey_whenTheFileWritesRenamedKeys() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(
        file, "orchestrator:\n  viewer:\n    tmuxSession: jagt\n  kittyFontSize: 12\n");

    List<String> stale = LocalConfigCheck.stale(file);

    assertThat(stale)
        .containsExactlyInAnyOrder(
            "orchestrator.kittyFontSize is now orchestrator.kitty.fontSize",
            "orchestrator.viewer.tmuxSession is now orchestrator.viewer.session");
  }

  @Test
  void namesTheReason_whenTheFileWritesRetiredKey() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(file, "orchestrator:\n  ui: true\n");

    List<String> stale = LocalConfigCheck.stale(file);

    assertThat(stale).containsExactly("orchestrator.ui is retired: the board is the only surface");
  }

  @Test
  void namesTheReason_whenTheFileWritesRetiredNestedKey() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(
        file, "orchestrator:\n  codeReview:\n    mergeRequestDefaults:\n      squash: true\n");

    List<String> stale = LocalConfigCheck.stale(file);

    assertThat(stale)
        .containsExactly(
            "orchestrator.codeReview.mergeRequestDefaults is retired: "
                + "the code host's own settings squash and remove the branch");
  }

  @Test
  void namesNothing_whenTheFileWritesCurrentKeysOnly() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(
        file, "orchestrator:\n  viewer:\n    session: jagt\n  kitty:\n    fontSize: 12\n");

    assertThat(LocalConfigCheck.stale(file)).isEmpty();
  }

  @Test
  void namesNothing_whenThereIsNoFile() throws IOException {
    assertThat(LocalConfigCheck.stale(dir.resolve("jagt.yml"))).isEmpty();
  }
}
