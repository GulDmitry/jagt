package dev.jagt.orchestrator.port.reach;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ReachLostTest {

  @Test
  void aLostReachIsNeededWithNoProjectAndNoVariableUnlessSaidOtherwise() {
    ReachLost lost = new ReachLost("glab", "git.example.invalid", List.of(), "signed out");

    assertThat(lost.scope().need()).isEqualTo(ReachNeed.NEEDED);
    assertThat(lost.scope().project()).isEmpty();
    assertThat(lost.scope().variable()).isEmpty();
  }

  @Test
  void aScopeCarriesItsNeedProjectAndVariable() {
    ReachLost lost =
        new ReachLost(
            "sentry",
            "sentry.example.invalid",
            List.of(),
            "token rejected",
            0L,
            new ReachLost.Scope(ReachNeed.OPTIONAL, "shop", "SENTRY_TOKEN"));

    assertThat(lost.scope().need()).isEqualTo(ReachNeed.OPTIONAL);
    assertThat(lost.scope().project()).isEqualTo("shop");
    assertThat(lost.scope().variable()).isEqualTo("SENTRY_TOKEN");
  }

  @Test
  void settingTheRetryTimeKeepsTheScope() {
    ReachLost lost =
        new ReachLost(
                "glab",
                "h",
                List.of(),
                "said",
                0L,
                new ReachLost.Scope(ReachNeed.OPTIONAL, "shop", "GL_TOKEN"))
            .withRetryAt(7L);

    assertThat(lost.retryAt()).isEqualTo(7L);
    assertThat(lost.scope()).isEqualTo(new ReachLost.Scope(ReachNeed.OPTIONAL, "shop", "GL_TOKEN"));
  }

  @Test
  void settingTheProjectOrTheVariableKeepsTheOtherScopeFields() {
    ReachLost lost =
        new ReachLost("glab", "h", List.of(), "said").withProject("shop").withVariable("GL_TOKEN");

    assertThat(lost.scope()).isEqualTo(new ReachLost.Scope(ReachNeed.NEEDED, "shop", "GL_TOKEN"));
  }

  @Test
  void settingTheNeedKeepsTheOtherScopeFields() {
    ReachLost lost =
        new ReachLost("sentry", "h", List.of(), "said")
            .withProject("shop")
            .withVariable("SENTRY_TOKEN")
            .withNeed(ReachNeed.OPTIONAL);

    assertThat(lost.scope())
        .isEqualTo(new ReachLost.Scope(ReachNeed.OPTIONAL, "shop", "SENTRY_TOKEN"));
  }
}
