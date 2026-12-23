package dev.jagt.orchestrator.flow.role;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.StopKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterStopKindsTest {

  @ParameterizedTest
  @CsvSource({
    "NONE,false",
    "LIFT,true",
    "HOST_READ,false",
    "SESSION_ALIVE,false",
    "SESSION_REPORT,true",
    "DEPLOY_READ,false",
    "INPUT_READ,false",
    "VERIFY_READ,false",
    "PAUSE,false"
  })
  void asksTheMasterOnlyAboutStopThatEndsOnLiftOrTheSessionsReport(StopKind kind, boolean asked) {
    assertThat(MasterStopKinds.asked(kind)).isEqualTo(asked);
  }

  @Test
  void listsEveryKindItAsksAbout() {
    assertThat(MasterStopKinds.askedKinds())
        .containsExactly(StopKind.LIFT, StopKind.SESSION_REPORT);
  }
}
