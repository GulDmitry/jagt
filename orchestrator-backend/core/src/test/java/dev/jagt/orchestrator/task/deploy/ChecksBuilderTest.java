package dev.jagt.orchestrator.task.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChecksBuilderTest {

  @Test
  void keepsEveryOtherFieldWhereToBuilderChangesOne() {
    Checks checks =
        Checks.builder()
            .pipelineStatus("failed")
            .checksTip("aaa")
            .headTip("bbb")
            .pipelineUrl("https://host/p/1")
            .unverified(List.of("lint"))
            .unresolvedThreads(2)
            .build();

    Checks changed = checks.toBuilder().checksTip("ccc").build();

    assertThat(changed.checksTip()).isEqualTo("ccc");
    assertThat(changed.toBuilder().checksTip("aaa").build()).isEqualTo(checks);
  }
}
