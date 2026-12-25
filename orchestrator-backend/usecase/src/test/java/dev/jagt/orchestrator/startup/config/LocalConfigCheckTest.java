package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalConfigCheckTest {

  @TempDir private Path dir;

  @Tag("scenario:config-keys/a-renamed-key-in-the-local-file")
  @Test
  void namesTheNewKeyWhenTheFileWritesRenamedKeys() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(
        file, "orchestrator:\n  viewer:\n    tmuxSession: jagt\n  sessionHost: herdr\n");

    List<String> stale = LocalConfigCheck.stale(file);

    assertThat(stale)
        .containsExactlyInAnyOrder(
            "orchestrator.sessionHost is now orchestrator.multiplexer",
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
    Files.writeString(file, "orchestrator:\n  viewer:\n    session: jagt\n  multiplexer: herdr\n");

    assertThat(LocalConfigCheck.stale(file)).isEmpty();
  }

  @Tag("scenario:config-keys/a-misspelt-key-in-the-local-file")
  @Test
  void namesTheNearestKeyWhenTheFileWritesMisspeltKey() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(file, "orchestrator:\n  projects:\n    demo:\n      basebranch: main\n");

    assertThat(LocalConfigCheck.stale(file))
        .containsExactly(
            "orchestrator.projects.demo.basebranch is unknown: no setting reads it."
                + " Did you mean orchestrator.projects.demo.baseBranch?");
  }

  @Test
  void namesNoNearestKeyWhenTheFileWritesKeyFarFromEveryKnownKey() throws IOException {
    Path file = dir.resolve("jagt.yml");
    Files.writeString(file, "orchestrator:\n  zzzzzzzz: 1\n");

    assertThat(LocalConfigCheck.stale(file))
        .containsExactly("orchestrator.zzzzzzzz is unknown: no setting reads it.");
  }

  @Test
  void namesNothingWhenThereIsNoFile() throws IOException {
    assertThat(LocalConfigCheck.stale(dir.resolve("jagt.yml"))).isEmpty();
  }
}
