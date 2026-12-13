import { onDetailClick, onVerbClick } from "./chips.js";
import { runGlobal } from "./verbs.js";
import { showReport } from "./dialogs.js";
import { t } from "../core/i18n.js";

onVerbClick(runGlobal);

onDetailClick((chip, said) => showReport(t(chip.key), said));
