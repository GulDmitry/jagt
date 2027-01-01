package dev.jagt.orchestrator.protocol.gateway;

public sealed interface Party {

  record Session() implements Party {}

  record SubAgent() implements Party {}

  record Role() implements Party {}

  record Job() implements Party {}

  record Human() implements Party {}

  record Tracker() implements Party {}

  record CodeHost() implements Party {}

  record Jagt() implements Party {}
}
