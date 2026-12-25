package dev.jagt.orchestrator.service.role.folder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.brief.RoleBriefs;
import dev.jagt.orchestrator.service.role.HeaderChips.HeaderChip;
import dev.jagt.orchestrator.service.role.HeaderChips.Kind;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class EditedBriefChipsTest {

  private final RoleBriefs briefs = mock(RoleBriefs.class);
  private final EditedBriefChips chips = new EditedBriefChips(briefs);

  @Test
  @Tag("scenario:judgement-resilience/an-edited-brief-is-flagged")
  void showsOnePlainMarkNamingEveryEditedBriefFile() {
    when(briefs.edited()).thenReturn(List.of("roles/master/brief.md", "roles/session/brief.md"));

    assertThat(chips.chips())
        .containsExactly(
            new HeaderChip(
                "brief-edited",
                null,
                Kind.NOTE,
                null,
                "roles/master/brief.md\nroles/session/brief.md"));
  }

  @Test
  @Tag("scenario:judgement-resilience/a-brief-equal-to-the-shipped-one")
  void showsNothingWhereNoBriefDiffersFromItsShippedCopy() {
    when(briefs.edited()).thenReturn(List.of());

    assertThat(chips.chips()).isEmpty();
  }
}
