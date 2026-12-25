package dev.jagt.orchestrator.adapter.worktree.compose;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ComposeProjectsTest {

  @Test
  void selectsOnlyProjectsWhoseComposeFileLiesUnderTheWorktree() {
    String json =
        """
        [{"Name":"alpha","ConfigFiles":"/work/wt/app/compose.yml,/work/other/o.yml"},
         {"Name":"beta","ConfigFiles":"/work/other/compose.yml"},
         {"Name":"gamma","ConfigFiles":"/work/wt-sibling/compose.yml"}]
        """;

    List<String> projects = ComposeProjects.under(json, List.of(Path.of("/work/wt")));

    assertThat(projects).containsExactly("alpha");
  }
}
