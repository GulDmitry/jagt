package dev.jagt.orchestrator.service.master;

import lombok.With;

@With
public record TestPanelBriefsBuilder(String judgeBy, String worksTo) {

  public static TestPanelBriefsBuilder panelBriefs() {
    return new TestPanelBriefsBuilder("judge hard", "never commit unasked");
  }

  public PanelBriefs build() {
    return new PanelBriefs(judgeBy, worksTo);
  }
}
