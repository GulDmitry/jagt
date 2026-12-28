package dev.jagt.orchestrator.job.refine.source;

import java.nio.file.Path;

/** A source's record file could not be read; its cursor stays where it was. */
public class SourceUnreadable extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public SourceUnreadable(Path file, Throwable cause) {
    super("cannot read " + file, cause);
  }
}
