import "./ui/bindings.js";
import "./ui/keys.js";
import "./ui/theme.js";
import { listen } from "./ui/events.js";
import { showVersion } from "./ui/header.js";

showVersion();
listen();
