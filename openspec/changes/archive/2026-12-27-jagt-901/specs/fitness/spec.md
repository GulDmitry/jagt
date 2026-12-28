## ADDED Requirements

### Requirement: A baselined row fails on a swapped item
A `baseline: true` row SHALL fail on an item its `fitness-baselines/<id>.txt` lacks and on a listed one no longer measured (0382).
#### Scenario: A baselined row swaps an item at an equal count
- **WHEN** a baselined row measures an item its file lacks and lacks one it lists **THEN** it fails naming both
