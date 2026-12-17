import { checksSection, jobsSection } from "./jobsSection.js";
import { statusSection, stopSection } from "./stateSections.js";
import { cardSection } from "./cardSection.js";
import { legendSection } from "./legendSection.js";
import { panes } from "./panes.js";

export const sections = [
  cardSection,
  statusSection,
  stopSection,
  ...panes,
  jobsSection,
  checksSection,
  legendSection,
];
