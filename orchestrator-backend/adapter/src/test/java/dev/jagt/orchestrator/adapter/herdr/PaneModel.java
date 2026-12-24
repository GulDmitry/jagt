package dev.jagt.orchestrator.adapter.herdr;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;

@Getter
final class PaneModel {

  private final String id;
  private final String tabId;
  private String screen = "$ ";
  private boolean launched;
  private boolean agentRunning;
  private String unechoed = "";
  private final Map<String, String> tokens = new LinkedHashMap<>();

  PaneModel(String id, String tabId) {
    this.id = id;
    this.tabId = tabId;
  }

  void launch(boolean running) {
    launched = true;
    agentRunning = running;
  }

  void show(String text) {
    screen = text;
  }

  void append(String text) {
    screen = screen + text;
  }

  void report(Map<String, String> reported) {
    tokens.putAll(reported);
  }

  void hold(String text) {
    unechoed = text;
  }

  void echoed() {
    screen = screen + unechoed;
    unechoed = "";
    launch(true);
  }
}
