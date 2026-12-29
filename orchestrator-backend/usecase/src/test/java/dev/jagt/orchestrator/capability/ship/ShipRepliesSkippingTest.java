package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.review.CodeReviewConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ShipRepliesSkippingTest {

  @Test
  @Tag("scenario:review-actors/a-ship-after-the-board-posted")
  void namesTheNotesTheBoardPostedSoTheShipLeavesThemAlone() {
    String step = ShipReplies.skipping(ConfigFile.defaults(), Set.of("22", "21"));

    assertThat(step).contains("NEVER post them again").contains("notes 21, 22");
  }

  @Test
  @Tag("scenario:review-actors/a-ship-after-the-board-posted")
  void namesNothingWhereTheBoardPostedNoBlock() {
    assertThat(ShipReplies.skipping(ConfigFile.defaults(), Set.of())).isEmpty();
  }

  @Test
  @Tag("scenario:review-actors/a-ship-after-the-board-posted")
  void namesNothingWherePostingWasTurnedOff() {
    ConfigFile config =
        ConfigFile.defaults()
            .withCodeReview(CodeReviewConfig.defaults().withPostReviewReplies(false));

    assertThat(ShipReplies.skipping(config, Set.of("21"))).isEmpty();
  }
}
