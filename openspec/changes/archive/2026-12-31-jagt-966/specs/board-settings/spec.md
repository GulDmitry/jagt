## MODIFIED Requirements

### Requirement: Dialog buttons keep their padding from the border and the separator
Every button row of every dialog of the board SHALL keep the dialog's padding from its border, in both themes.
Close SHALL keep its header's padding from the header's separator line.
A rule that holds for every dialog SHALL give that padding, never a rule naming one dialog.
#### Scenario: The project form opens
- **WHEN** the human opens the project form from the Projects section
- **THEN** Close keeps the header's top padding from the separator
- **AND** the submit button keeps the form's bottom padding from the dialog's bottom edge
#### Scenario: A restart is due
- **WHEN** a restart is due in the open settings dialog
- **THEN** its button stands 14px above the dialog's bottom edge and 16px inside its right edge
#### Scenario: Any dialog of the style book opens
- **WHEN** the new-task, settings or project dialog of the style book opens
- **THEN** its last control keeps 14px from the bottom edge and 16px from the side edges
