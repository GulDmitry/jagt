package dev.jagt.orchestrator.service.master;

/** What makes a finding the same one in a later round, however it is worded. */
public record FindingIdentity(String file, String anchor, String kind) {}
