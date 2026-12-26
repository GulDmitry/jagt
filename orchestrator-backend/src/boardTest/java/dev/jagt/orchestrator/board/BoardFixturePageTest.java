package dev.jagt.orchestrator.board;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import java.util.Objects;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardFixturePageTest extends BoardPageContext {

  private static final long FIXED_TIME = 1_700_000_000_000L;

  @Autowired
  BoardFixturePageTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  @Tag("scenario:board-test/a-fixture-page-runs-on-the-fixture-s-clock")
  void aFixturePageShowsTheTimeTheFixtureSet() {
    openBoard();
    getPages().setClockTime(FIXED_TIME);

    Number shown = (Number) Objects.requireNonNull(getPage().evaluate("Date.now()"));

    assertThat(shown.longValue()).isEqualTo(FIXED_TIME);
  }
}
