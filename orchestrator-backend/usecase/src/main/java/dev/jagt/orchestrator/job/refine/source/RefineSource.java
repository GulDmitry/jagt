package dev.jagt.orchestrator.job.refine.source;

import java.util.List;

/** One record the role reads: the items it holds after a cursor, oldest first. */
public interface RefineSource {

  String id();

  List<RefineItem> since(long cursor);
}
