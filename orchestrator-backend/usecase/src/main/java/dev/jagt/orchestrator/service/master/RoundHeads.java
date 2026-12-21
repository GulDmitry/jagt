package dev.jagt.orchestrator.service.master;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

/** {@code heads}: each repository's commit, by project, that the round was read over. */
@JsonIgnoreProperties(ignoreUnknown = true)
record RoundHeads(long round, Map<String, String> heads) {}
