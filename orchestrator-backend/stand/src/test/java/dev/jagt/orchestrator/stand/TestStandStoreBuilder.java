package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import lombok.With;

@With
public record TestStandStoreBuilder(Path dir) {

  public static TestStandStoreBuilder standStore(Path dir) {
    return new TestStandStoreBuilder(dir);
  }

  public StandStore build() {
    StandStore store = new StandStore(dir, "http://127.0.0.1:1");
    store.requests().createRequest("feature", "main", "t", "");
    return store;
  }
}
