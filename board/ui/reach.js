import { onReachClick } from "./chips.js";
import { reachText } from "../core/reachtext.js";
import { runGlobal } from "./verbs.js";
import { showReport } from "./dialogs.js";
import { t } from "../core/i18n.js";

const login = document.createElement("button");
login.textContent = t("header.reach.login");
login.onclick = () => {
  login.closest("dialog")?.close();
  runGlobal("login");
};

onReachClick((lost) => {
  let extra = null;
  if (lost.some((one) => one.fix.length)) {
    extra = login;
  }
  showReport(t("header.reach.title"), reachText(lost), { extra });
});
