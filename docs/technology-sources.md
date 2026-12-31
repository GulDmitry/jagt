# Technology sources

[← README](../README.md) · the official source, version and check date of each third-party technology jagt's practice follows.
The rule is a requirement of [`spec-changes`](../openspec/specs/spec-changes/spec.md); `TechnologySourcesTest` holds the table to it.
A row exists for each tool of the [installation prerequisites](installation.md#technologies), optional ones included,
and each direct plugin of the build.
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
| Codex CLI | https://developers.openai.com/codex/cli | unpinned: not installed on the machine checked | 2026-12-23 |
| Node | https://nodejs.org/docs/latest/api/ | 26.15.1, `node --version`; jagt needs 18+ | 2026-12-23 |
| OpenCode | https://opencode.ai/docs/ | 2.5.1, `opencode --version` | 2026-12-23 |
| terminal-notifier | https://github.com/julienXX/terminal-notifier | 3.1.0, `terminal-notifier -version` | 2026-12-23 |
| libnotify | https://gitlab.gnome.org/GNOME/libnotify | unpinned: a Linux package, not installed on the macOS machine checked | 2026-12-23 |
| dunst | https://dunst-project.org/documentation/ | unpinned: a Linux package, not installed on the macOS machine checked | 2026-12-23 |
| lsof | https://github.com/lsof-org/lsof | 4.91, `lsof -v` | 2026-12-23 |
| Docker | https://docs.docker.com/engine/ | 29.8.2, `docker --version` | 2026-12-23 |
| kind | https://kind.sigs.k8s.io/docs/ | 0.33.0, `kind version` | 2026-12-23 |
| Gradle | https://gradle.org/releases/ | 9.9.4, `gradle-wrapper.properties` with the checksum of its distribution page | 2026-12-25 |
| kubectl | https://kubernetes.io/docs/reference/kubectl/ | 1.38.0, `kubectl version --client` | 2026-12-23 |
| Spring Boot (`spring-boot`) | https://docs.spring.io/spring-boot/ | 4.1.4, `libs.versions.toml` | 2026-12-24 |
| Spring dependency management (`spring-dependency-management`) | https://github.com/spring-gradle-plugins/dependency-management-plugin | 1.1.7, `libs.versions.toml` | 2026-12-22 |
| GraalJS (`org.graalvm.polyglot:polyglot`, `org.graalvm.polyglot:js`) | https://www.graalvm.org/latest/reference-manual/js/ | 25.0.5, `libs.versions.toml` | 2026-12-22 |
| Error Prone (`errorprone`) | https://github.com/tbroyer/gradle-errorprone-plugin | plugin 5.2.0, Error Prone 2.52.0, `libs.versions.toml` | 2026-12-22 |
| PIT (`pitest`, `pitest-gradle-plugin`) | https://github.com/szpak/gradle-pitest-plugin | plugin 1.19.0, PIT 1.30.2, `libs.versions.toml` | 2026-12-22 |
| Spotless (`spotless-plugin-gradle`) | https://github.com/diffplug/spotless/tree/main/plugin-gradle | 8.11.0, `libs.versions.toml` | 2026-12-22 |
| CycloneDX (`cyclonedx-gradle-plugin`) | https://github.com/CycloneDX/cyclonedx-gradle-plugin | 3.6.1, `libs.versions.toml` | 2026-12-22 |
| OpenSpec | https://github.com/Fission-AI/OpenSpec | 2.4.2, `openspec --version` | 2026-12-22 |
| GitLab job failure reasons (`failure_reason`) | https://gitlab.com/gitlab-org/gitlab/-/blob/master/app/models/concerns/enums/ci/commit_status.rb | `server_timeout_running`, `job_execution_server_timeout`, `missing_dependency_failure`, `job_execution_timeout` read in the source; not a pinned GitLab version | 2026-12-30 |
| OTLP (OpenTelemetry protocol) | https://opentelemetry.io/docs/specs/otlp/ | 1.12.0, the `opentelemetry-proto` release; OTLP/HTTP JSON logs, no SDK | 2026-12-24 |
