## ADDED Requirements

### Requirement: A deletion under openspec/changes is refused from any working directory
`no-change-dir-delete` SHALL refuse `rm`, `rmdir`, `git rm` and `find -delete` of a path under `openspec/changes`,
spelled in full or relative to a `cd` or `pushd` into it.
A change leaves the folder only by `openspec archive`. A deletion elsewhere, `../specs/x` from inside the folder included, and quoted text SHALL pass.
#### Scenario: A deletion after cd
- **WHEN** the line is `cd openspec/changes && rm -rf abc-42` or `cd openspec/changes && find abc-42 -delete` **THEN** refused
- **WHEN** the line is `cd docs && rm -rf abc-42` or `cd openspec/changes && rm -rf ../specs/x` **THEN** it passes
#### Scenario: A deletion by full path
- **WHEN** the line is `find openspec/changes -delete` or `git rm -r openspec/changes/abc-42` **THEN** refused; `find openspec/changes -name x` passes
