package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CgroupLimitsTest {

  @Test
  void readsTheMemoryLimit(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("memory.max"), "4294967296\n");

    assertThat(new CgroupLimits(root).limits().memoryLimitBytes()).contains(4_294_967_296L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"max", "garbage"})
  void readsNoMemoryLimitWhereNoneIsSet(String written, @TempDir Path root) throws IOException {
    Files.writeString(root.resolve("memory.max"), written + "\n");

    assertThat(new CgroupLimits(root).limits().memoryLimitBytes()).isEmpty();
  }

  @Test
  void readsTheMemoryInUse(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("memory.current"), "1073741824\n");

    assertThat(new CgroupLimits(root).limits().memoryUsedBytes()).contains(1_073_741_824L);
  }

  @ParameterizedTest
  @CsvSource({"'200000 100000',2.0", "'50000 100000',0.5"})
  void readsTheProcessorsAsQuotaOverPeriod(String written, double expected, @TempDir Path root)
      throws IOException {
    Files.writeString(root.resolve("cpu.max"), written + "\n");

    assertThat(new CgroupLimits(root).limits().processors()).contains(expected);
  }

  @ParameterizedTest
  @ValueSource(strings = {"max 100000", "200000 0"})
  void readsNoProcessorsWhereTheQuotaIsNone(String written, @TempDir Path root) throws IOException {
    Files.writeString(root.resolve("cpu.max"), written + "\n");

    assertThat(new CgroupLimits(root).limits().processors()).isEmpty();
  }

  @Test
  void answersNothingWhereTheMachineHasNoControlGroup(@TempDir Path root) {
    var limits = new CgroupLimits(root).limits();

    assertThat(limits.memoryLimitBytes()).isEqualTo(Optional.empty());
    assertThat(limits.memoryUsedBytes()).isEqualTo(Optional.empty());
    assertThat(limits.processors()).isEqualTo(Optional.empty());
  }
}
