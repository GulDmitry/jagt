package dev.jagt.orchestrator.job.refine.source;

import java.util.List;

/** Every record the role reads, in the order it reads them. */
public record RefineSources(List<RefineSource> all) {}
