package dev.jagt.orchestrator.guard.check;

import dev.jagt.orchestrator.guard.write.ShellWrites;

/** Refuses a Bash call that writes anything: for a session that only reads. */
public final class ReviewerReadOnly implements CommandCheck {

  private static final String REASON =
      """
      Refused: this session is read-only: no commit, push, reset, checkout, apply, rm, mv, cp, \
      touch, mkdir, ln, chmod, redirect, sed -i, perl -i, tee, curl -o, dd of=, or a Python \
      write. Report the finding instead.\
      """;

  @Override
  public Verdict judge(String input) {
    return ShellWrites.of(input).isEmpty() ? Verdict.pass() : Verdict.refuse(REASON);
  }
}
