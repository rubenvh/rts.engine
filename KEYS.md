# Emacs cheat sheet for this project

`C-` = Ctrl, `M-` = Alt. Press a prefix (e.g. `C-c`) and wait: **which-key** lists what comes next.
Config lives in `%APPDATA%\.emacs`.

## Survival
| Keys | Action |
|---|---|
| `C-g` | Cancel whatever you're doing |
| `C-x C-s` / `C-x C-f` | Save / open file |
| `C-/` | Undo |
| `C-s` / `C-r` | Search forward / backward (repeat to jump to next) |
| `M-%` | Search and replace |
| `M-x` | Run any command by name |
| `C-h k` / `C-h f` / `C-h v` | Describe a key / function / variable |
| `C-x o` | Switch to other window |
| `C-x 1` / `2` / `3` / `0` | Only this window / split below / split right / close this window |
| `C-x b` / `C-x k` | Switch / kill buffer |

## REPL and evaluation (CIDER)
| Keys | Action |
|---|---|
| `C-c M-j` | Start REPL and connect (jack-in) |
| `C-c C-q` | Quit REPL |
| `C-c C-z` | Jump between code and REPL |
| `C-c C-k` | Load (compile) the whole buffer |
| `C-x C-e` or `C-c C-e` | Evaluate the form before the cursor |
| `C-c C-c` | Evaluate the top-level form (defn) at point |
| `C-c M-n M-n` | Switch REPL to this file's namespace |
| `C-c M-o` | Clear REPL output |
| `C-c C-d d` | Show documentation for symbol at point |
| `M-.` / `M-,` | Jump to definition / jump back |

## Testing (CIDER)
Test namespaces must compile, otherwise the run fails with confusing errors.

| Keys | Action |
|---|---|
| `C-c C-t t` | Run test at point |
| `C-c C-t n` | Run tests in this namespace |
| `C-c C-t p` | Run all project tests |
| `C-c C-t r` | Re-run failed tests |

Outside Emacs: `clojure -X:test`

## Structural editing (paredit)
Paredit keeps parentheses balanced, so you can't delete just one paren.

| Keys | Action |
|---|---|
| `C-<right>` / `C-<left>` | Slurp / barf forward (pull in / push out the next form) |
| `C-M-<left>` / `C-M-<right>` | Slurp / barf backward |
| `M-s` | Splice (remove surrounding parens) |
| `M-r` | Raise (replace parent with the form at point) |
| `M-(` | Wrap form in parens |
| `C-k` | Kill to end of form |
| `C-M-f` / `C-M-b` | Move forward / backward over a form |
| `C-M-u` / `C-M-d` | Move up / down a nesting level |

## Navigation and projects
| Keys | Action |
|---|---|
| `F8` | Toggle the file-tree sidebar (treemacs; `?` inside shows its keys) |
| `C-x p f` | Find file in project |
| `C-x p g` | Grep in project |
| `C-x p b` | Switch to a project buffer |
| `C-x p d` | Open project root in Dired |
| `C-x p p` | Switch project |

## LSP: diagnostics and refactoring (eglot + clojure-lsp)
| Keys | Action |
|---|---|
| `M-.` / `M-,` | Go to definition / back |
| `M-?` | Find references |
| `M-x eglot-rename` | Rename symbol across the project |
| `M-x eglot-code-actions` | Offered fixes and refactorings |
| `C-c f` | Format the whole buffer |
| `M-x eglot-format` | Format region (or buffer if none selected) |
| `M-x flymake-show-buffer-diagnostics` | List lint problems in this file |
| `M-x flymake-goto-next-error` | Jump to the next problem |

## Git (magit)
| Keys | Action |
|---|---|
| `M-x magit-status` | Open the git status screen |
| `s` / `u` | Stage / unstage the item at point |
| `c c` | Commit (finish with `C-c C-c`) |
| `P p` | Push |
| `q` | Close the magit buffer |

## Themes
| Keys | Action |
|---|---|
| `M-x load-theme` | Try a theme (current: `doom-monokai-classic`) |
| `M-x disable-theme` | Turn a theme off |
