## ADDED Requirements

### Requirement: Dialog buttons keep their padding from the border and the separator
Every button row of the `jagt.yml` settings dialog and its project form SHALL keep the dialog's padding from the dialog border,
and Close SHALL keep its header's padding from the header's separator line, in both themes.
#### Scenario: The project form opens
- **WHEN** the human opens the project form from the Projects section
- **THEN** Close sits as far above the header's separator as the header's top padding, and the submit button as far above the dialog's bottom edge as the form's bottom padding
