import * as read from "./read.js";
import { open as openEditor, reveal } from "./editor.js";
import { useEffect, useRef, useState } from "preact/hooks";

/**
 * @typedef {import("./read.js").Tree} Tree
 * @typedef {import("./read.js").Repo} Repo
 * @typedef {import("./read.js").Content} Content
 * @typedef {import("./read.js").Found} Found
 * @typedef {import("./read.js").Picked} Picked
 */

/**
 * @param {Tree[]} trees
 * @returns {Picked | null}
 */
const firstOf = (trees) => {
  const tree = trees.find((each) => each.files.length);
  if (!tree) {
    return null;
  }
  const [first] = tree.files;
  return {
    line: 0,
    path: tree.files.find((name) => /^readme/iu.test(name)) || first,
    project: tree.project,
  };
};

/** @param {string} id @param {string} mode */
const useReads = (id, mode) => {
  const [trees, setTrees] = useState(/** @type {Tree[] | null} */ (null));
  const [picked, setPicked] = useState(/** @type {Picked | null} */ (null));
  const [file, setFile] = useState(/** @type {Content | null} */ (null));
  const [changes, setChanges] = useState(/** @type {Repo[] | null} */ (null));
  const [failure, setFailure] = useState("");
  const said = (/** @type {Error} */ error) => setFailure(error.message);
  useEffect(() => {
    read.tree(id).then((list) => {
      setTrees(list);
      setPicked(firstOf(list));
    }, said);
  }, [id]);
  useEffect(() => {
    if (mode === "changes") {
      read.changes(id).then((list) => {
        setChanges(list);
        setFailure("");
      }, said);
    }
  }, [mode, id]);
  useEffect(() => {
    if (!picked) {
      return;
    }
    setFile(null);
    read.file(id, picked).then(
      (content) => {
        setFile(content);
        setFailure("");
      },
      (error) => {
        if (picked.change?.gone) {
          setFile({ kind: "TEXT", path: picked.path, text: "" });
        } else {
          said(error);
        }
      },
    );
  }, [picked?.project, picked?.path, picked?.change]);
  return { changes, failure, file, picked, said, setPicked, trees };
};

/** @param {Content | null} file @param {Picked | null} picked @param {(error: Error) => void} said */
const useEditor = (file, picked, said) => {
  const host = useRef(/** @type {HTMLDivElement | null} */ (null));
  useEffect(() => {
    let gone = false;
    /** @type {(() => void) | null} */
    let stop = null;
    const view = host.current;
    if (view && picked && file?.kind === "TEXT") {
      openEditor(view, file, picked).then((close) => {
        if (gone) {
          return close();
        }
        stop = close;
        return picked.line && !picked.change && reveal(view, picked.line);
      }, said);
    }
    return () => {
      gone = true;
      if (stop) {
        stop();
      }
    };
  }, [file]);
  return host;
};

/** @param {string} id @param {Picked | null} picked @param {(error: Error) => void} said */
const useSearch = (id, picked, said) => {
  const [found, setFound] = useState(/** @type {Found | null} */ (null));
  /** @param {SubmitEvent & { currentTarget: HTMLFormElement }} event */
  const search = (event) => {
    event.preventDefault();
    const query = String(new FormData(event.currentTarget).get("q")).trim();
    if (!query) {
      return setFound(null);
    }
    return read.search(id, picked?.project || "", query).then(setFound, said);
  };
  return { found, search, setFound };
};

/** @param {{ id: string }} task */
export const useCode = (task) => {
  const [mode, setMode] = useState("files");
  const reads = useReads(task.id, mode);
  const { picked, said } = reads;
  return {
    ...reads,
    host: useEditor(reads.file, picked, said),
    mode,
    setMode,
    ...useSearch(task.id, picked, said),
  };
};
