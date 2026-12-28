import { sessionRows, showLog } from "./toast.js";
import { showReport } from "./dialogs.js";
import { t } from "../core/i18n.js";

showLog(() => showReport(t("log.title"), "", { rows: sessionRows() }));
