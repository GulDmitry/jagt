package dev.jagt.orchestrator.service.master;

import java.util.List;

/** What a re-asked Master is told: whether it is stuck, and the moves its cases allow. */
public record PanelRefused(boolean stuck, List<String> allowed) {}
