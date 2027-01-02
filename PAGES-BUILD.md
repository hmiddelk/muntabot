# Publishing muntabot with my own study guide PDFs on GitHub Pages

How https://hmiddelk.github.io/muntabot/ is built and refreshed. It serves BR's muntabot, but its links
go to my own copies of the Swedish and English study guide (`compendium.pdf`, `compendium-en.pdf`). These
copies are built locally from a "consolidated" introprog branch (master plus my open PRs). The process
is manual and has several traps, so follow the steps in order.

Last refresh: 2027-01-02. introprog master 53b8af56 + PRs #1112, #1114, #1116-#1122; muntabot = BR's
9c481e8 + branch `pages-src-2027-01-02` (started from `pages-src-2027-01-01`, since BR's master had not
moved); site = `gh-pages`. One English title changed in the tables, 3.1.19 "Random seed: same random
numbers every time"; all page numbers are the same (973 = 973 rows). The Swedish PDF was not rebuilt, since
nothing in it changed. If a PR drops a section from
one edition only, the section numbers shift and `sbt gen` falls under its floor: keep the heading in both
editions.

## The pieces

Three local folders, each a git worktree:

| folder | repo / branch | role |
|---|---|---|
| `~/introprog2026/cons` | introprog, `consolidated-YYYY-MM-DD` | builds both PDFs and the heading tables |
| `~/muntabot-pages` | muntabot fork, `pages-src-YYYY-MM-DD` | muntabot source; compiles to `main.js` |
| `~/muntabot-ghpages` | muntabot fork, `gh-pages` (no shared history) | exactly the files the website serves |

My fork `hmiddelk/muntabot` has two remotes locally: `origin` = my fork, `upstream` = BR's
`bjornregnell/muntabot`. **Everything is pushed to `origin` only.**

The `pages-src-*` branch is BR's `master` plus one commit of my own: in
`src/main/scala/compendium.scala`

```scala
val baseSv = "https://hmiddelk.github.io/muntabot/compendium.pdf"
val baseEn = "https://hmiddelk.github.io/muntabot/compendium-en.pdf"
```

(BR's version points at `lunduniversity.github.io/pgk/...`), plus the four generated tables below. Since
2026-12-21 it also carries an English landing-page fix in `texts.scala` (the "read about the oral exam"
link goes to section -1.7 of my `compendium-en.pdf`), a remembered language choice in `lang.scala` and
`apps/muntabot.scala` (stored in the browser's localStorage under `muntabot.lang`; the page also sets
`<html lang="en">`/`"sv"`), a default from the browser language when nothing is saved (Swedish if the
browser's language starts with "sv", otherwise English; BR's default is always Swedish), an English tab
title on the All questions page (`apps/app.scala`, `apps/rehearsal.scala`), `translate="no"` plus
`<meta name="google" content="notranslate">` in `public/index.html`, and this file.

Why the translation block: muntabot has its own Swedish and English versions. A Swedish page
machine-translated by Chrome looks like broken English (Swedish function names, "whether" for "if",
missing spaces next to code, "mutabote" in the tab). That was Chrome, not muntabot.

## What triggers what

| step | where | trigger |
|---|---|---|
| introprog PDFs + heading tables | my machine, `cons` | I run sbt |
| copy tables into muntabot | my machine | manual copy (Copy 1) |
| `main.js` that gets published | my machine, `sbt fullLinkJS` | I run sbt |
| compile check | GitHub Actions "build" | automatic, every push to any branch |
| publish the site | GitHub Pages | automatic, push to `gh-pages` |

Two automations run on GitHub, and **neither runs the publishing chain**:

1. **"build"** (`.github/workflows/main.yml`, inherited from BR) runs `sbt fullLinkJS` on Ubuntu and
   Windows on every push and pull request. It only checks that the code compiles; the `main.js` it builds
   is discarded. A red run can be an outside failure: on 2026-12-21 Maven Central answered
   `HTTP 429 Too Many Requests` and sbt could not even be downloaded.
2. **"pages build and deployment"** (GitHub-managed, Pages mode "deploy from a branch" = `legacy`) copies
   the files on `gh-pages` to the website, about 30 s. It compiles nothing.

Pages facts that matter:

- A **push to `gh-pages` starts the deployment by itself.** Do *not* also request a build right after
  a push: a second run cancels the first. The builds API then reports the cancelled run as "errored,
  Page build failed".
- **Changing the Pages settings does not deploy** (e.g. switching the source branch). After a settings
  change, request a build: `gh api -X POST repos/hmiddelk/muntabot/pages/builds`.
- Status: `gh api repos/hmiddelk/muntabot/pages/builds/latest` (`queued` -> `building` -> `built`, with
  the commit it published).
- Browsers cache `main.js` for 10 minutes (`cache-control: max-age=600`), and a new Chrome *window*
  shares that cache. After a deploy, **hard reload (Ctrl+Shift+R) or use an Incognito window**, or you
  will see the old version.

## Refresh recipe

### 1. Build introprog (in `cons`)

Merge the branches you want into a fresh consolidated branch from introprog `upstream/master`. Then:

```
cd ~/introprog2026/cons
sbt "autotranslateProject/run --cache-only"
sbt pdfCompendiumEn
sbt pdfCompendium
sbt gen
```

- `sbt gen` reads the bookmarks of **both** PDFs, so it must run after both are built.
- It checks a floor: `[heading-map] OK: measured N within floor M`. The floor is in
  `autotranslate/heading-map-baseline.txt` (782 on 2026-12-21).
- **Trap:** the next `autotranslateProject/run` empties `compendium-en/`, including `compendium-en.pdf`.
  Do Copy 2 before running it again, or rebuild the PDF.

### 2. Copy 1: heading tables, introprog -> muntabot source

Start the source branch from BR's current `master` and bring my commits along. Either merge BR's
`master` into the previous `pages-src-*` branch, or start fresh and cherry-pick my commits (URLs,
`texts.scala`, the language memory, this file):

```
cd ~/muntabot-pages
git fetch upstream
git checkout -b pages-src-YYYY-MM-DD upstream/master
git branch --unset-upstream          # see "Wrong push target" below
git cherry-pick <my commits>         # or re-apply the two baseSv/baseEn lines by hand
```

Copy the four files `sbt gen` wrote, unchanged:

```
for f in headings-GENERATED.scala headings-En-GENERATED.scala \
         heading-translate-GENERATED.scala translations-GENERATED.scala; do
  cp ~/introprog2026/cons/target/$f src/main/scala/$f
done
```

| file | contents |
|---|---|
| `headings-GENERATED.scala` | every Swedish heading: (heading, section number, printed page, PDF page), e.g. `("Muntligt prov", "-1.7", 15, 44)` |
| `headings-En-GENERATED.scala` | the same for the English PDF, row by row in the **same order**, e.g. `("Oral exam", "-1.7", 15, 44)` |
| `heading-translate-GENERATED.scala` | Swedish heading -> English heading, e.g. `"Resurstider" -> "Help Sessions"` |
| `translations-GENERATED.scala` | the glossary's concept map |

`concept-headings-En-GENERATED.scala` is **not** made by introprog (it comes from muntabot's own
translation script): keep BR's version.

Checks:

- Both heading tables have the same number of rows (973 = 973 on 2026-12-22). English mode pairs them
  row by row; if the counts differ, muntabot silently falls back to the Swedish PDF.
- `git diff` against BR's last sync shows only changes you can explain.

Do not use introprog's `sbt syncMuntabot` for this: it writes into a hard-coded folder,
`~/bjornregnell/muntabot` (the clone of BR's repo), not into `~/muntabot-pages`.

### 3. Build muntabot

Run it **from the muntabot folder**, otherwise sbt binds to the introprog build:

```
cd ~/muntabot-pages
sbt "clean;fullLinkJS"
```

Result: `target/scala-3.8.4/muntabot-opt/main.js` (about 1.1 MB). It contains everything: the four
tables, the two URLs and all texts.

### 4. Copy 2: site files -> gh-pages

| copy from | to `~/muntabot-ghpages/` |
|---|---|
| `~/muntabot-pages/target/scala-3.8.4/muntabot-opt/main.js` | `main.js` |
| `~/introprog2026/cons/compendium/compendium.pdf` | `compendium.pdf` |
| `~/introprog2026/cons/compendium-en/compendium-en.pdf` | `compendium-en.pdf` |

`index.html` and `style.css` come from the `public/` folder of my `pages-src-*` branch. `index.html` is
MY version (BR's plus the translation block above): if BR changed his, merge his change into mine, then
copy mine. Copy `style.css` if BR changed it (`cmp`). Keep the empty `.nojekyll` file; it makes Pages
serve the files as they are.

Checks before committing:

- `grep -c 'hmiddelk.github.io/muntabot/compendium' main.js` is not 0 (my URLs are in).
- Both PDFs have the expected page count (`pdfinfo`) and today's compilation date (first pages).

### 5. Commit, push, verify

```
# source branch first, then the site
git -C ~/muntabot-pages push -u origin pages-src-YYYY-MM-DD
git -C ~/muntabot-ghpages push origin gh-pages
```

Then:

- `gh api repos/hmiddelk/muntabot/pages/builds/latest` shows `built` with the new `gh-pages` commit.
- Download the live files and compare them with the local ones (the query string bypasses the CDN cache):
  `curl -s -o main.js "https://hmiddelk.github.io/muntabot/main.js?nocache=$(date +%s)"`, then `cmp`.
  Same for both PDFs.
- BR's repo is untouched: `gh api repos/bjornregnell/muntabot/branches` lists only his branches.
- Hard reload in the browser.

## Why the three site files must come from the same build

`main.js` does not link to headings by name but to **page numbers**: "Oral exam" becomes
`compendium-en.pdf#page=44`. Those numbers come from the tables, and the tables were measured on one
particular pair of PDFs. If `main.js` were built from one build's tables and the PDFs came from another,
a section that moved by even one page would send every later link to the wrong page, with no error
anywhere. So `main.js` and both PDFs always come from the same `cons` build and are pushed together in
one `gh-pages` commit.

## Traps

1. **Wrong push target.** A branch created with `git checkout -b X upstream/master` *tracks BR's repo*,
   so a plain `git push` would go there. Run `git branch --unset-upstream` right after creating it, push
   only with `origin` named, and check BR's repo afterwards.
2. **Deleted English PDF.** `autotranslateProject/run` empties `compendium-en/` in introprog.
3. **Stale browser.** Hard reload after every deploy (10-minute cache).
4. **Redundant build request.** A manual Pages build request right after a push cancels the push's own
   deployment.
5. **sbt in the wrong folder.** `sbt fullLinkJS` must run in `~/muntabot-pages`.
