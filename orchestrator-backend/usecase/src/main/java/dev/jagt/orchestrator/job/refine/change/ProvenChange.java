package dev.jagt.orchestrator.job.refine.change;

import java.util.Map;

/** A change as files by path, the cause it names and what the replay on a past commit said. */
public record ProvenChange(String rootCause, Map<String, String> files, String replay) {}
