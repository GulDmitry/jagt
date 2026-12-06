package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestMasterReviewBuilder(
    long round, String diff, @Nullable String kind, String inputs) {

  public static TestMasterReviewBuilder masterReview() {
    return new TestMasterReviewBuilder(1_000, "abc123", "PLAIN", "in1");
  }

  public static TestMasterReviewBuilder bareMasterReview() {
    return new TestMasterReviewBuilder(1_000, "", "", "");
  }

  public StoredReview build() {
    return new StoredReview(
        round,
        diff,
        kind,
        inputs,
        List.of(
            new RoleRead(
                "acceptance",
                new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE))));
  }
}
