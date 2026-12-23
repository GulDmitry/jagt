package dev.jagt.orchestrator.task.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AtomicFilesTest {

  @Test
  void replacesTheWholeContentLeavingNoTemporaryFile(@TempDir Path dir) throws IOException {
    Path file = dir.resolve("state.json");
    Files.writeString(file, "old and longer");

    AtomicFiles.write(file, "new".getBytes(StandardCharsets.UTF_8));

    assertThat(Files.readString(file)).isEqualTo("new");
    assertThat(dir.toFile().list()).containsExactly("state.json");
  }

  @Test
  void writesATextAsUtf8AndCreatesAMissingFolder(@TempDir Path dir) throws IOException {
    Path file = dir.resolve("deep").resolve("note.txt");

    AtomicFiles.write(file, "Grüsse");

    assertThat(Files.readAllBytes(file)).isEqualTo("Grüsse".getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void appendsALineToTheLinesAFileHoldsAndCreatesAMissingFile(@TempDir Path dir)
      throws IOException {
    Path file = dir.resolve("deep").resolve("moves.jsonl");

    AtomicFiles.append(file, "first\n");
    AtomicFiles.append(file, "second\n");

    assertThat(Files.readString(file)).isEqualTo("first\nsecond\n");
    assertThat(dir.resolve("deep").toFile().list()).containsExactly("moves.jsonl");
  }

  @Test
  void leavesNoTemporaryFileWhenTheMoveFails(@TempDir Path dir) throws IOException {
    Path target = dir.resolve("target");
    Files.createDirectories(target.resolve("child"));

    assertThatThrownBy(() -> AtomicFiles.write(target, "x".getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(IOException.class);

    assertThat(dir.toFile().list()).containsExactly("target");
  }
}
