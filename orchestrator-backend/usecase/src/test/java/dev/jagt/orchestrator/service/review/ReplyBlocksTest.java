package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReplyBlocksTest {

  @Test
  void numberDropsTheDriversPrefix() {
    assertThat(ReplyBlocks.number("issue-30")).isEqualTo("30");
    assertThat(ReplyBlocks.number("21")).isEqualTo("21");
  }

  @Test
  void aBlocksReplyIsWhatFollowsItsVerdictOrItsWholeBodyWithoutOne() {
    ReplyBlocks parsed =
        ReplyBlocks.parse(
            """
            ## http://mr/1#note_21
            Author: person alice
            > rename
            FIXED - Done.

            ## http://mr/1#note_22
            Author: bot review-bot
            > typo
            Will look at it.
            """);

    assertThat(parsed.blocks())
        .extracting(ReplyBlocks.Block::reply)
        .containsExactly("Done.", "Will look at it.");
  }
}
