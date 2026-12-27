package dev.jagt.orchestrator.service.log;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeptRecordsTest {

  @Test
  void answersWrittenAndHoldsTheTextWhereTheFolderCanBeMade(@TempDir Path root) throws Exception {
    Path file = root.resolve("kept").resolve("record.txt");

    Writing written = KeptRecords.write(file, "whole\n");

    assertThat(written).isEqualTo(new Writing.Written());
    assertThat(Files.readString(file)).isEqualTo("whole\n");
  }

  @Test
  void answersWrittenAndHoldsTheBytesWhereTheFolderCanBeMade(@TempDir Path root) throws Exception {
    Path file = root.resolve("record.bin");

    Writing written = KeptRecords.write(file, "bytes".getBytes(StandardCharsets.UTF_8));

    assertThat(written).isEqualTo(new Writing.Written());
    assertThat(Files.readString(file)).isEqualTo("bytes");
  }

  @Test
  void answersUnwrittenNamingTheCauseWhereAnotherFileTakesTheFolderName(@TempDir Path root)
      throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file");

    Writing written = KeptRecords.write(blocked.resolve("record.txt"), "whole\n");

    assertThat(written)
        .isInstanceOfSatisfying(
            Writing.Unwritten.class, unwritten -> assertThat(unwritten.cause()).isNotBlank());
  }

  @Test
  void answersUnwrittenWhereTheBytesCannotBeWritten(@TempDir Path root) throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file");

    Writing written =
        KeptRecords.write(blocked.resolve("record.bin"), "bytes".getBytes(StandardCharsets.UTF_8));

    assertThat(written).isInstanceOf(Writing.Unwritten.class);
  }

  @Test
  void appendsTheLinesToWhatTheFileHolds(@TempDir Path root) throws Exception {
    Path file = Files.writeString(root.resolve("ledger.txt"), "one\n");

    Writing written = KeptRecords.append(file, "two\n");

    assertThat(written).isEqualTo(new Writing.Written());
    assertThat(Files.readString(file)).isEqualTo("one\ntwo\n");
  }

  @Test
  void answersUnwrittenWhereTheLinesCannotBeAppended(@TempDir Path root) throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file");

    Writing written = KeptRecords.append(blocked.resolve("ledger.txt"), "two\n");

    assertThat(written).isInstanceOf(Writing.Unwritten.class);
  }
}
