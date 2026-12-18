package dev.jagt.orchestrator.service.master;

import java.util.List;
import java.util.Optional;

record PanelAsked(
    String question,
    String decided,
    List<String> said,
    List<String> tracker,
    boolean stuck,
    Optional<List<String>> allowed) {}
