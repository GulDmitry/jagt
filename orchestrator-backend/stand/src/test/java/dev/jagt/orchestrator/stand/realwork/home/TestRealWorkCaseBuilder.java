package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import java.util.List;
import lombok.With;

@With
public record TestRealWorkCaseBuilder(
    String id, List<ExampleProject> projects, Arrival arrives, Expectation expects) {

  public static TestRealWorkCaseBuilder realWorkCase() {
    return new TestRealWorkCaseBuilder(
        "Z1", List.of(), new Arrival(List.of(), "", "a switch"), new Expectation("", "", ""));
  }

  public RealWorkCase build() {
    return new RealWorkCase(id, "Invented", Track.BOTH, projects, arrives, expects, List.of());
  }
}
