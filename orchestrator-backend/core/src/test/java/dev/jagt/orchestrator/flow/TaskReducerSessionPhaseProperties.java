package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionSign;
import java.util.List;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.junit.jupiter.api.Tag;

class TaskReducerSessionPhaseProperties {

  @Property
  void phaseIsFunctionOfTheSignsWhereverSignsOfReplacedSessionLand(
      @ForAll("sequences") List<SessionSign> signs,
      @ForAll("sequences") List<SessionSign> replaced) {
    List<SessionSignsModel.Moment> moments = SessionSignsModel.spaced(signs);

    var clean = SessionSignsModel.landed(moments);
    var noisy = SessionSignsModel.landedAmid(moments, replaced);

    assertThat(noisy).isEqualTo(clean);
    assertThat(Liveness.phase(noisy)).isEqualTo(Liveness.phase(clean));
  }

  @Property
  @Tag("scenario:session-host/signs-of-one-instant-arrive-in-any-order")
  void phaseIsFunctionOfTheSignsWhateverOrderSignsOfOneInstantLand(
      @ForAll("tieGroups") List<List<SessionSign>> groups, @ForAll long seed) {
    var arrived = SessionSignsModel.landed(SessionSignsModel.ties(groups));
    var reordered = SessionSignsModel.landed(SessionSignsModel.tiesReordered(groups, seed));

    assertThat(Liveness.phase(reordered)).isEqualTo(Liveness.phase(arrived));
  }

  @Provide
  Arbitrary<List<SessionSign>> sequences() {
    return SessionSignsArbitraries.sequences();
  }

  @Provide
  Arbitrary<List<List<SessionSign>>> tieGroups() {
    return SessionSignsArbitraries.tieGroups();
  }
}
