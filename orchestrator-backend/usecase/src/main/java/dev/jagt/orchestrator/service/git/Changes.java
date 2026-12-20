package dev.jagt.orchestrator.service.git;

import java.util.List;

/** A bounded read of what changed: {@code totals} are git's own count where {@code cut}. */
public record Changes(String patch, boolean cut, Totals totals, List<String> untracked) {}
