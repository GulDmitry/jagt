package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs.DiffRead;
import java.util.List;
import lombok.With;

@With
public record TestPreShipTreeBuilder(DiffRead diffRead, Judgement judgement) {

  public static TestPreShipTreeBuilder preShipTree() {
    return new TestPreShipTreeBuilder(new DiffRead("+line\n", ""), ready());
  }

  public TestPreShipTreeBuilder withDiff(String diff) {
    return withDiffRead(new DiffRead(diff, ""));
  }

  public TestPreShipTreeBuilder withUnreadableDiff() {
    return withDiffRead(new DiffRead("# proj\njagt could not read it: no remote\n", "no remote"));
  }

  public TestPreShipTreeBuilder judgedReady(Finding... findings) {
    return withJudgement(ready(findings));
  }

  public TestPreShipTreeBuilder judgedFailed(String cause) {
    return withJudgement(Judgement.failed(cause));
  }

  private static Judgement ready(Finding... findings) {
    return new Judgement("", Verdict.READY, List.of(findings), "", List.of(), "", Press.NONE);
  }
}
