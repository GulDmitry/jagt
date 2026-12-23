package dev.jagt.orchestrator.job.codereview.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CodeReviewerModelRoleTest {

  private final InstalledRoles installed = mock(InstalledRoles.class);
  private final CodeReviewSettings settings = mock(CodeReviewSettings.class);

  @ParameterizedTest
  @CsvSource({
    "code-reviewer, true, true",
    "code-reviewer, false, false",
    "triage, true, false",
  })
  void runsOnlyWhereItsFolderIsInstalledAndItIsEnabled(
      String folder, boolean enabled, boolean runs) {
    when(installed.readers()).thenReturn(List.of(folder));
    when(settings.load()).thenReturn(new Settings(enabled, false, 5000, 1.0));

    assertThat(new CodeReviewerModelRole(installed, settings).running()).isEqualTo(runs);
  }

  @Test
  void isNamedByItsRolesFolder() {
    assertThat(new CodeReviewerModelRole(installed, settings).id()).isEqualTo("code-reviewer");
  }
}
