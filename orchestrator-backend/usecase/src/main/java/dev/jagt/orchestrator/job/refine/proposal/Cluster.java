package dev.jagt.orchestrator.job.refine.proposal;

import java.util.List;

/**
 * The items of one class that make a proposal due, oldest first; {@code recurred} after an accepted
 * fix; {@code rejection} is the human's reason where the class's last proposal was closed unmerged,
 * else blank.
 */
public record Cluster(
    String key, String kind, List<ClassedItem> items, boolean recurred, String rejection) {}
