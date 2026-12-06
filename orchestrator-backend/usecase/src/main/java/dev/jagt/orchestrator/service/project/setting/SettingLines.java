package dev.jagt.orchestrator.service.project.setting;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * A key of the configuration file edited as lines: only the key's own line changes, so every
 * comment, blank line, alignment and the order of every other key stay.
 */
public final class SettingLines {

  private static final JsonMapper JSON = new JsonMapper();

  private final List<String> lines;
  private final SettingRegions regions;

  private SettingLines(String file) {
    lines = new ArrayList<>(List.of(file.split("\n", -1)));
    regions = new SettingRegions(lines);
  }

  /**
   * The file with the value at {@code path} set; a missing key and its missing sections are written
   * at the end of the deepest section that exists.
   */
  public static String changed(String file, List<String> path, Object value) {
    SettingLines at = new SettingLines(file);
    SettingRegions.Region region = at.regions.root();
    for (int i = 0; i < path.size(); i++) {
      int found = at.regions.find(region, path.get(i));
      if (found < 0) {
        at.insert(region, path.subList(i, path.size()), value);
        break;
      }
      if (i == path.size() - 1) {
        at.replace(found, value);
      } else {
        region = at.inner(found);
      }
    }
    return String.join("\n", at.lines);
  }

  /** The file with every inline mapping on the way to {@code path} written as a block. */
  public static String blocked(String file, List<String> path) {
    SettingLines at = new SettingLines(file);
    SettingRegions.Region region = at.regions.root();
    for (String segment : path) {
      int found = at.regions.find(region, segment);
      if (found < 0) {
        break;
      }
      String value = at.regions.parts(found).value();
      if (value.startsWith("{") && !"{}".equals(value.replace(" ", ""))) {
        at.expand(found);
      } else if (!value.isEmpty()) {
        break;
      }
      region = at.regions.region(found);
    }
    return String.join("\n", at.lines);
  }

  private void insert(SettingRegions.Region region, List<String> chain, Object value) {
    StringBuilder indent = new StringBuilder(regions.childIndent(region));
    List<String> written = new ArrayList<>();
    for (int i = 0; i < chain.size() - 1; i++) {
      written.add(indent + chain.get(i) + ":");
      indent.append(FlowMappingText.STEP);
    }
    written.add(indent + chain.get(chain.size() - 1) + ": " + JSON.writeValueAsString(value));
    lines.addAll(region.to(), written);
  }

  private void replace(int at, Object value) {
    SettingRegions.Parts parts = regions.parts(at);
    if (parts.value().isEmpty() && regions.trimmed(at + 1, regions.end(at)) > at + 1) {
      throw new IllegalArgumentException(parts.key() + " holds a section, not a value");
    }
    String gap = parts.gap().isEmpty() ? " " : parts.gap();
    String head = parts.indent() + parts.key() + ":" + gap + JSON.writeValueAsString(value);
    if (parts.comment().isEmpty()) {
      lines.set(at, head);
      return;
    }
    int column = lines.get(at).length() - parts.comment().length();
    lines.set(at, head + " ".repeat(Math.max(1, column - head.length())) + parts.comment());
  }

  private void expand(int at) {
    SettingRegions.Parts parts = regions.parts(at);
    List<String> written = new ArrayList<>();
    written.add(
        parts.indent()
            + parts.key()
            + ":"
            + (parts.comment().isEmpty() ? "" : "  " + parts.comment()));
    FlowMappingText.block(parts.value(), parts.indent() + FlowMappingText.STEP, written);
    lines.remove(at);
    lines.addAll(at, written);
  }

  private SettingRegions.Region inner(int at) {
    String value = regions.parts(at).value();
    if (value.startsWith("{")) {
      expand(at);
    } else if (!value.isEmpty()) {
      throw new IllegalArgumentException(
          regions.parts(at).key() + " holds the value " + value + ", not a section");
    }
    return regions.region(at);
  }
}
