package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.declared.EndpointProperties;
import dev.jagt.orchestrator.testing.FakeHost;
import lombok.With;

@With
public record TestHookEndpointBuilder(int port) {

  public static TestHookEndpointBuilder hookEndpoint() {
    return new TestHookEndpointBuilder(8290);
  }

  public HookEndpoint build() {
    return new HookEndpoint(new EndpointProperties(null, null, null), port, FakeHost.machine());
  }
}
