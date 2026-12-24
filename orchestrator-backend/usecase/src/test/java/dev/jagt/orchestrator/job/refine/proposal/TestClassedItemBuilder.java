package dev.jagt.orchestrator.job.refine.proposal;

public record TestClassedItemBuilder(String key, String kind, long at, String task) {

  public static TestClassedItemBuilder classedItem() {
    return new TestClassedItemBuilder("a", "other", 0, "ABC-1");
  }

  public TestClassedItemBuilder withKey(String key) {
    return new TestClassedItemBuilder(key, kind, at, task);
  }

  public TestClassedItemBuilder withKind(String kind) {
    return new TestClassedItemBuilder(key, kind, at, task);
  }

  public TestClassedItemBuilder withAt(long at) {
    return new TestClassedItemBuilder(key, kind, at, task);
  }

  public TestClassedItemBuilder withTask(String task) {
    return new TestClassedItemBuilder(key, kind, at, task);
  }

  public ClassedItem build() {
    return new ClassedItem(key, kind, at, task, "stops", "s", "");
  }
}
