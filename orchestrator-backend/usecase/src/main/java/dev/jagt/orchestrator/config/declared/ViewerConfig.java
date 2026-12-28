package dev.jagt.orchestrator.config.declared;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record ViewerConfig(
    @With(AccessLevel.NONE) @Nullable String session,
    @With(AccessLevel.NONE) @Nullable String viewMode,
    @With(AccessLevel.NONE) @Nullable Boolean keepViewer) {

  public static final List<String> VIEW_MODES = List.of("shared", "tab-per-task");

  public static boolean knowsViewMode(String mode) {
    return VIEW_MODES.stream().anyMatch(known -> known.equalsIgnoreCase(mode));
  }

  public static ViewerConfig defaults() {
    return new ViewerConfig(null, null, null);
  }

  public boolean keepViewerOrDefault() {
    return keepViewer == null || keepViewer;
  }

  public boolean sharedView() {
    return viewMode == null || "shared".equalsIgnoreCase(viewMode);
  }
}
