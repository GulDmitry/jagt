package dev.jagt.orchestrator.service.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class SnapshotNameTest {

  @Test
  void readsTheStampOfASnapshotNameBack() {
    String name = SnapshotName.of(LocalDateTime.of(2026, 10, 28, 10, 15, 30), "ABC-42");

    assertThat(SnapshotName.stampOf(name)).contains(LocalDateTime.of(2026, 10, 28, 10, 15, 30));
  }

  @Test
  void readsNoStampOfALegacyZip() {
    assertThat(SnapshotName.stampOf("archive-20250101-0000.zip")).isEmpty();
  }

  @Test
  void readsNoStampOfANameShorterThanOne() {
    assertThat(SnapshotName.stampOf("261028")).isEmpty();
  }
}
