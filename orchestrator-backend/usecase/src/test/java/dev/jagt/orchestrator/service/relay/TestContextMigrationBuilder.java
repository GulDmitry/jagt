package dev.jagt.orchestrator.service.relay;

import lombok.With;

@With
public record TestContextMigrationBuilder() {

  public static TestContextMigrationBuilder contextMigration() {
    return new TestContextMigrationBuilder();
  }

  public ContextMigration build() {
    return new ContextMigration();
  }
}
