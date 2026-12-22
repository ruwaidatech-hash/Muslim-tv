# Workflow: Add a press entry

**When to use this:** an article, or a YouTube video, about this project.

1. Add a row `| Outlet | [Headline](<url>) | Date |` to the right country section of `docs/PRESS.md`, in the
   headline's own language. The link must open and show the article: no syndicated copies, no auto-generated
   listings, nothing that cannot be checked. One row per article: an outlet often publishes its own short link
   to an article it already lists (`?p=<id>` on WordPress sites, `?cod=<id>`, `/article<id>.html`), and a second
   row for that address counts one article twice - a short link redirects to the permalink, so put the
   permalink in the row that is already there. Where a link lands is one command:
   `curl -sIL -o /dev/null -w '%{url_effective}\n' <url>` prints the address it ends at, so a row whose output
   is not the URL in it is a second address for an article the page already has. The same outlet re-titling a
   piece is the other shape, and no redirect gives that one away: the outlet and the headline are what show
   the two rows are the same article.
2. Update the counts: the `docs/PRESS.md` intro line, its index line, the card's alt text in `README.md`
   ("and N more: N articles from N countries") and `MORE` in `tools/readme_featured.py`.
   Redrawing `docs/featured.png` and `docs/card.jpg` needs Pillow, which the performance requirements install:
   `tools/venv/bin/pip install -r tools/requirements-perf.txt`, then
   `tools/venv/bin/python -I tools/readme_featured.py Fredoka.ttf docs/featured.png` and
   `tools/venv/bin/python -I tools/readme_card.py Fredoka.ttf docs/card.jpg`. Fredoka is the variable TTF from Google Fonts and its
   file is not in the repo, so that first argument is the path of the copy you downloaded; each script says
   so when the path is wrong. If you cannot redraw them, say so in the PR.
3. A video goes in the `## Videos` section at the end of the same page, not in a country section:
   `| Channel | [Title](<url>) | Date | Views |`, in the table's date form (`27&nbsp;Oct`), newest first.
   Two numbers above that table move with it:
   the `[N videos]` count at the end of the intro line (its link points at the section itself), and the day
   in `views as of <date>` - no earlier than the newest row's date, so a video posted after the last read leaves the line
   stale ("the views are 'as of 27 Oct' and the newest video is dated 28 Oct"). A row added without moving
   the count fails as "the intro says 229 videos and the Videos section holds 230 rows".

Then run the tests with the checkout's venv: `tools/venv/bin/python -m unittest discover -s tests -v`.
[`README.md`'s by-hand block](../../README.md) builds it, and it is where `tools/requirements.txt` puts the
`adb_shell` the suite imports - under the system `python3` those checks skip and the run still says OK. The
picture, card and wallpaper checks need Pillow as well: `tools/requirements-perf.txt` adds it, and without it
they are reported as skips, not failures.
