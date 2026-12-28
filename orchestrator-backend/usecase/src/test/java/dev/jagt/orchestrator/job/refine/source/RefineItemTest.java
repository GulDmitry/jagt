package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RefineItemTest {

  @Test
  @Tag("scenario:refine/a-red-check-keeps-its-head-commit")
  void keepsTheCommitTheRecordNamed() {
    RefineItem item = new RefineItem("moves", 1L, "ABC-1", "lint red", "abc123");

    assertThat(item.ref()).isEqualTo("abc123");
  }
}
