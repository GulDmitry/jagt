package dev.jagt.orchestrator.stand;

import java.nio.file.Path;

final class DrivenWorld implements StandWorld {

  private final StandSite site;
  private final LiveJagt live;
  private final Timeline timeline;
  private final String task;

  DrivenWorld(StandSite site, LiveJagt live, Timeline timeline, String task) {
    this.site = site;
    this.live = live;
    this.timeline = timeline;
    this.task = task;
  }

  @Override
  public StandStore store() {
    return site.store();
  }

  @Override
  public StandProject project() {
    return site.project();
  }

  @Override
  public Path scratch(String name) {
    return site.root().resolve(name);
  }

  @Override
  public void note(String event) {
    timeline.note(event);
  }

  @Override
  public int relaysSeen() {
    return timeline.relays().relaysSeen();
  }

  @Override
  public void say(String line) {
    live.engine().board().say(task, line);
  }

  @Override
  public void restart(Restart how) {
    live.restart(how);
  }
}
