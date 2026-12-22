# Technology sources

[← README](../README.md) · the official source, version and check date of each third-party technology jagt's practice follows.
The rule is a requirement of [`spec-changes`](../openspec/specs/spec-changes/spec.md); `TechnologySourcesTest` holds the table to it.
A row exists for each tool of the [installation prerequisites](installation.md#technologies) and each direct plugin of the build.
Each practice is checked against the source it names, never from memory; a refresh re-checks the rows older than 90 days.
Standard of each sphere: [0180](decisions/0180-each-spheres-industry-standard-is-jagts-floor.md).

| technology | official source | version jagt uses | checked |
|---|---|---|---|
| Java | https://openjdk.org/projects/jdk/25/ | 25 (`.tool-versions`) | 2026-12-22 |
| git | https://git-scm.com/docs | 2.39.5, `git --version` | 2026-12-22 |
| curl | https://curl.se/docs/ | 8.7.1, `curl --version` | 2026-12-22 |
| Claude Code | https://code.claude.com/docs | 2.1.352, `claude --version` | 2026-12-22 |
| herdr | https://herdr.dev | 0.9.5, `herdr --version` | 2026-12-22 |
| tmux | https://github.com/tmux/tmux/wiki | 3.8a, `tmux -V` | 2026-12-22 |
| pgrep | https://gitlab.com/procps-ng/procps | unpinned: the OS's own, no `--version` on macOS | 2026-12-22 |
| kitty | https://sw.kovidgoyal.net/kitty/ | 0.51.1, `kitty --version` | 2026-12-22 |
| Ghostty | https://ghostty.org/docs | 1.4.0, `ghostty --version` | 2026-12-22 |
| bubblewrap | https://github.com/containers/bubblewrap | unpinned: a distro package, not installed on the macOS machine checked | 2026-12-22 |
| socat | http://www.dest-unreach.org/socat/ | unpinned: a distro package, not installed on the macOS machine checked | 2026-12-22 |
| IntelliJ IDEA | https://www.jetbrains.com/help/idea/ | unpinned: the user's own editor, not installed on the machine checked | 2026-12-22 |
| VS Code | https://code.visualstudio.com/docs | 1.151.1, `code --version` | 2026-12-22 |
| Spring Boot (`spring-boot`) | https://docs.spring.io/spring-boot/ | 4.1.2, `libs.versions.toml` | 2026-12-22 |
| Spring dependency management (`spring-dependency-management`) | https://github.com/spring-gradle-plugins/dependency-management-plugin | 1.1.7, `libs.versions.toml` | 2026-12-22 |
| GraalJS (`org.graalvm.polyglot:polyglot`, `org.graalvm.polyglot:js`) | https://www.graalvm.org/latest/reference-manual/js/ | 25.0.5, `libs.versions.toml` | 2026-12-22 |
| Error Prone (`errorprone`) | https://github.com/tbroyer/gradle-errorprone-plugin | plugin 5.2.0, Error Prone 2.52.0, `libs.versions.toml` | 2026-12-22 |
| PIT (`pitest`, `pitest-gradle-plugin`) | https://github.com/szpak/gradle-pitest-plugin | plugin 1.19.0, PIT 1.30.2, `libs.versions.toml` | 2026-12-22 |
| Spotless (`spotless-plugin-gradle`) | https://github.com/diffplug/spotless/tree/main/plugin-gradle | 8.11.0, `libs.versions.toml` | 2026-12-22 |
| CycloneDX (`cyclonedx-gradle-plugin`) | https://github.com/CycloneDX/cyclonedx-gradle-plugin | 3.6.1, `libs.versions.toml` | 2026-12-22 |
| OpenSpec | https://github.com/Fission-AI/OpenSpec | 2.4.2, `openspec --version` | 2026-12-22 |
