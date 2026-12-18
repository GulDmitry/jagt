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
  void namesTheNewKeyWhenTheFileWritesRenamedKeys() throws IOException {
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
  void namesTheReasonWhenTheFileWritesRetiredKey() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(file, "orchestrator:\n  ui: true\n");

    List<String> stale = LocalConfigCheck.stale(file);

    assertThat(stale).containsExactly("orchestrator.ui is retired: the board is the only surface");
  }

  @Test
  void namesTheReasonWhenTheFileWritesRetiredNestedKey() throws IOException {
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
  void namesTheTiersWhenTheFileStillWritesAgentModel() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(file, "orchestrator:\n  agent:\n    model: sonnet\n");

    assertThat(LocalConfigCheck.stale(file))
        .containsExactly(
            "orchestrator.agent.model is retired: a session starts on the first rung of"
                + " `agent.tiers`");
  }

  @Test
  void namesNothingWhenTheFileWritesCurrentKeysOnly() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(
        file, "orchestrator:\n  viewer:\n    session: jagt\n  kitty:\n    fontSize: 12\n");

    assertThat(LocalConfigCheck.stale(file)).isEmpty();
  }

  @Test
  void namesNothingWhenThereIsNoFile() throws IOException {
    assertThat(LocalConfigCheck.stale(dir.resolve("jagt.yml"))).isEmpty();
  }
}
