package dev.jagt.orchestrator.service.master;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@code settled}: what the round ruled, requests for evidence left out. */
@JsonIgnoreProperties(ignoreUnknown = true)
record SettledRound(long round, List<FindingIdentity> settled) {}
