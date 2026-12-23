package dev.jagt.orchestrator.job.codereview.role;

import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.service.role.model.ModelRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CodeReviewerModelRole implements ModelRole {

  private final InstalledRoles installed;
  private final CodeReviewSettings settings;

  @Override
  public String id() {
    return CodeReviewSettings.ROLE;
  }

  @Override
  public boolean running() {
    return installed.readers().contains(CodeReviewSettings.ROLE) && settings.load().enabled();
  }
}
