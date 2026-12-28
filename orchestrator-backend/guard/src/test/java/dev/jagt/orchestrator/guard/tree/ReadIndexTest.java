package dev.jagt.orchestrator.guard.tree;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReadIndexTest {

  @Test
  void countsEachReadOnceWhateverTheNumberOfCalls(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(transcript, "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/one.md\"}}\n");

    new ReadIndex(tmp.resolve("state")).wholeReads(transcript);
    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/a/one.md");
  }

  @Test
  void addsOnlyTheReadsGainedSinceTheLastCall(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(transcript, "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/one.md\"}}\n");
    new ReadIndex(tmp.resolve("state")).wholeReads(transcript);
    Files.writeString(
        transcript,
        "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/two.md\"}}\n",
        StandardOpenOption.APPEND);

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/a/one.md", "/a/two.md");
  }

  @Test
  void leavesTheLineBeingWrittenUntilItsNewlineArrives(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(transcript, "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/one.md\"}}");
    var unfinished = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);
    Files.writeString(transcript, "\n", StandardOpenOption.APPEND);

    var finished = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(unfinished).isEmpty();
    assertThat(finished).containsExactly("/a/one.md");
  }

  @Test
  void startsOverWhenTheTranscriptIsReplacedByShorterOne(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(
        transcript, "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/a-long-name.md\"}}\n");
    new ReadIndex(tmp.resolve("state")).wholeReads(transcript);
    Files.writeString(transcript, "{\"name\":\"Read\",\"input\":{\"file_path\":\"/b.md\"}}\n");

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/b.md");
  }

  @Test
  void keepsTheReadsOfSessionAgentsAndSkipsRangedReads(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(
        transcript,
        """
        {"name":"Read","input":{"file_path":"/a/ranged.md","limit":5}}
        {"name":"Read","input":{"file_path":"/a/offset.md","offset":5}}
        {"name":"Read","input":{"file_path":"/a/main.md"}}
        """);
    Files.createDirectories(tmp.resolve("session/subagents"));
    Files.writeString(
        tmp.resolve("session/subagents/agent-1.jsonl"),
        "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/agent.md\"}}\n");

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactlyInAnyOrder("/a/main.md", "/a/agent.md");
  }

  @Test
  void leavesTheLineBeingWrittenAfterAnEmptyLineUntilItsNewlineArrives(@TempDir Path tmp)
      throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(transcript, "\n{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/one.md\"}}");
    new ReadIndex(tmp.resolve("state")).wholeReads(transcript);
    Files.writeString(transcript, "\n", StandardOpenOption.APPEND);

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/a/one.md");
  }

  @Tag("scenario:guards/an-edit-of-the-doc-is-no-read")
  @Test
  void countsNoEditOrWriteInputAsRead(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(
        transcript,
        """
        {"name":"Edit","input":{"file_path":"/a/edited.md","old_string":"a","new_string":"b"}}
        {"name":"Write","input":{"file_path":"/a/written.md","content":"c"}}
        {"name":"Read","input":{"file_path":"/a/read.md"}}
        """);

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/a/read.md");
  }

  @Test
  void ignoresAnOffsetLineHoldingNoNumber(@TempDir Path tmp) throws IOException {
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(transcript, "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/one.md\"}}\n");
    Files.createDirectories(tmp.resolve("state"));
    Files.writeString(tmp.resolve("state/session.jsonl.offsets"), "\tnowhere\n");

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/a/one.md");
  }

  @Test
  void readsTheLineCrossingTheChunkEnd(@TempDir Path tmp) throws IOException {
    int chunk = 8 * 1024 * 1024;
    String filler = "x".repeat(chunk - 11) + "\n";
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(
        transcript,
        filler + "{\"name\":\"Read\",\"input\":{\"file_path\":\"/a/straddle.md\"}}\n",
        StandardCharsets.ISO_8859_1);

    var reads = new ReadIndex(tmp.resolve("state")).wholeReads(transcript);

    assertThat(reads).containsExactly("/a/straddle.md");
  }
}
