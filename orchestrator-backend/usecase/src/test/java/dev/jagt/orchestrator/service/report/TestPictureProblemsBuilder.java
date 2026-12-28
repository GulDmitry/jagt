package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeReach;

public record TestPictureProblemsBuilder() {

  public static TestPictureProblemsBuilder pictureProblems() {
    return new TestPictureProblemsBuilder();
  }

  public PictureProblems build() {
    return new PictureProblems(_ -> new Reading.Gone<>(), new FakeReach());
  }
}
