package dev.jagt.orchestrator.capability.done;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.ConfigService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArchivedTranscriptsTest {

  @TempDir private Path root;

  private ArchivedTranscripts transcripts;
  private Path snapshot;

  @BeforeEach
  void transcriptsOfAnArchiveRetainingForThirtyDays() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    retentionDays: 30\n");
    ConfigService config = configService().withRoot(root).build(mock(AgentTranscript.class));
    transcripts = new ArchivedTranscripts(config);
    snapshot = Files.createDirectories(root.resolve("archive/261028-101530-ABC-42"));
  }

  @Test
  void keepsTheOriginalPathOfALogThatIsGone() {
    String gone = root.resolve("gone.jsonl").toString();

    List<String> held = transcripts.into(snapshot, List.of(gone));

    assertThat(held).containsExactly(gone);
  }

  @Test
  void leavesALogPastTheSizeLimitWhereItWasAndNamesItsSize() throws Exception {
    Path big = Files.write(root.resolve("big.jsonl"), new byte[10 * 1024 * 1024 + 1]);

    List<String> held = transcripts.into(snapshot, List.of(big.toString()));

    assertThat(held).containsExactly(big.toString());
    assertThat(snapshot.resolve("transcripts/01-big.jsonl")).doesNotExist();
    assertThat(snapshot.resolve("transcripts/01-big.jsonl.not-kept"))
        .hasContent("big.jsonl was 10485761 bytes, past the 10485760 kept");
  }

  @Test
  void copiesALogExactlyAsLargeAsTheSizeLimit() throws Exception {
    Path edge = Files.write(root.resolve("edge.jsonl"), new byte[10 * 1024 * 1024]);

    List<String> held = transcripts.into(snapshot, List.of(edge.toString()));

    assertThat(held).containsExactly(snapshot.resolve("transcripts/01-edge.jsonl").toString());
    assertThat(snapshot.resolve("transcripts/01-edge.jsonl")).hasSize(10L * 1024 * 1024);
  }

  @Test
  void numbersTwoLogsOfOneNameApart() throws Exception {
    Files.createDirectories(root.resolve("a"));
    Files.createDirectories(root.resolve("b"));
    Path first = Files.writeString(root.resolve("a/session.jsonl"), "one");
    Path second = Files.writeString(root.resolve("b/session.jsonl"), "two");

    List<String> held = transcripts.into(snapshot, List.of(first.toString(), second.toString()));

    assertThat(held)
        .containsExactly(
            snapshot.resolve("transcripts/01-session.jsonl").toString(),
            snapshot.resolve("transcripts/02-session.jsonl").toString());
    assertThat(snapshot.resolve("transcripts/02-session.jsonl")).hasContent("two");
  }
}
