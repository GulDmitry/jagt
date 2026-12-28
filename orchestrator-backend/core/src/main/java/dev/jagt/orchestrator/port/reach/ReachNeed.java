package dev.jagt.orchestrator.port.reach;

/** Whether the cycle can run without the seam a lost reach names. */
public enum ReachNeed {
  /** Every step that needs the seam is held while it stands lost. */
  NEEDED,
  /** The loss only shows; work goes on. */
  OPTIONAL
}
