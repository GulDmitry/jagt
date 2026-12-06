package dev.jagt.orchestrator.service.master;

import java.util.List;

record PanelAsked(
    String question, String decided, List<String> said, List<String> tracker, boolean stuck) {}
