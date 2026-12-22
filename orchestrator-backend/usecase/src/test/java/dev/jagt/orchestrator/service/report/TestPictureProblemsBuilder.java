package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.testing.FakeReach;
import java.util.Optional;

public record TestPictureProblemsBuilder() {

  public static TestPictureProblemsBuilder pictureProblems() {
    return new TestPictureProblemsBuilder();
  }

  public PictureProblems build() {
    return new PictureProblems(_ -> Optional.empty(), new FakeReach());
  }
}
