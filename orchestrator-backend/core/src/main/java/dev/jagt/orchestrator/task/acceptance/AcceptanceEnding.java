package dev.jagt.orchestrator.task.acceptance;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** How a check ended, each named in the record with the sha it checked. */
@Getter
@RequiredArgsConstructor
public enum AcceptanceEnding {
  PASSED("passed"),
  NOT_MET("not met"),
  UNPROVABLE("asks"),
  WAITING("waiting"),
  DECLINED("declined"),
  DISPUTED("disputes"),
  ESCALATED("disputes again"),
  DROPPED("dropped"),
  FAILED("failed"),
  OVER_BUDGET("over budget"),
  GONE("gone");

  /** The word a human reads in the log for this ending. */
  private final String label;
}
