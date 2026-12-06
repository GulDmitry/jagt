package dev.jagt.orchestrator.stand;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import tools.jackson.databind.JsonNode;

public record TestStandWorldBuilder(JsonNode openRequest) {

  public static TestStandWorldBuilder standWorld(JsonNode openRequest) {
    return new TestStandWorldBuilder(openRequest);
  }

  public StandWorld build() {
    StandWorld world = mock(StandWorld.class);
    StandStore store = mock(StandStore.class);
    MergeRequests requests = mock(MergeRequests.class);
    when(store.requests()).thenReturn(requests);
    when(world.store()).thenReturn(store);
    when(world.project()).thenReturn(mock(StandProject.class));
    when(world.openRequest()).thenReturn(Optional.of(openRequest));
    return world;
  }
}
