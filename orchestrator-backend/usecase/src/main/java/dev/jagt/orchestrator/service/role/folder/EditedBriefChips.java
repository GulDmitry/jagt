package dev.jagt.orchestrator.service.role.folder;

import dev.jagt.orchestrator.config.role.brief.RoleBriefs;
import dev.jagt.orchestrator.service.role.HeaderChips;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** One mark while a brief under {@code roles/} differs from the one jagt ships. */
@Component
@RequiredArgsConstructor
public class EditedBriefChips implements HeaderChips {

  private final RoleBriefs briefs;

  @Override
  public List<HeaderChip> chips() {
    List<String> edited = briefs.edited();
    if (edited.isEmpty()) {
      return List.of();
    }
    return List.of(
        new HeaderChip("brief-edited", null, Kind.NOTE, null, String.join("\n", edited)));
  }
}
