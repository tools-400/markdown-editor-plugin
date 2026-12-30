# Markdown Editor – Developer notes

How the plug-in works, how to test it and how to build its update site. For its use, see
[USAGE.md](USAGE.md), for its installation [README.md](README.md).

## Setup

* The target platform is the running platform (RDi). The code is Java 8 and uses only what
  Eclipse 4.6 (RDi 9.6) has, so that the same plug-in runs in RDi 9.6, 9.8 and 9.9.
* Projects in `eclipse`:
  * `Markdown Editor Plugin` with `Markdown Editor Feature` is the product.
  * `Markdown Editor JUnit` is a fragment of the plug-in with the tests, see [Tests](#tests).
  * `Markdown Editor Update Site` builds the update site, see [Update site](#update-site).
  * `Markdown Editor Launches (RDi 9.6)`, `(RDi 9.8)` and `(RDi 9.9)` have the launch
    configurations. Import only the project of the running RDi, because the selected bundles depend
    on the version.
* Projects in `build`:
  * `Markdown Editor Build` sets the version, packs the update site and creates the web pages.
  * `Markdown Editor Homepage` has the templates of the web pages.
* The repository [markdown-editor](https://github.com/tools-400/markdown-editor) has the published
  web pages with the update site in `docs`. Clone it next to this repository.
* The update site is `https://tools-400.github.io/markdown-editor/update-site/eclipse/rdi8.0/`.
* The logo is in `docs/assets` of `Markdown Editor Plugin`, not in the JAR file. The PNG files are
  made from `MarkdownEditor.svg`, `project-logo.png` of `Markdown Editor Homepage` is a copy of
  `MarkdownEditor.png`.
* The launch configurations `Markdown Editor (de)` and `(en)` start a test instance with the UI
  tools of iAgentBridge on the port 39296, 39298 or 39299. The plug-ins of iAgentBridge come from
  the workspace: import and open the projects `iAgentBridge Core Plugin` and `iAgentBridge UI
  Plugin`.

## Architecture

All classes are below `de.tools400.markdowneditor` in `Markdown Editor Plugin`.

| Package | Role |
|---|---|
| (root) | `MarkdownEditorPlugin` (activator, logging), `Messages` |
| `editor` | `MarkdownEditor` with the three pages, `MarkdownSourceEditor` (the text editor), `SplitPane`, `TableKeyListener` |
| `syntax` | syntax coloring: `MarkdownPartitionScanner` finds the code blocks, `MarkdownLineTokenizer` the parts of a line |
| `table` | `MarkdownTable` moves between cells and formats a table, without any class of Eclipse |
| `preview` | from the document to the browser, see [Preview](#preview) |

The three tabs show the same `SplitPane`, which hides the source or the preview. So there is only
one browser and one text editor.

### Preview

1. `MarkdownRenderer` converts the document to HTML with commonmark. Each block gets the number of
   its line in the attribute `data-line`, which the scrolling needs. The conversion runs in a thread
   of its own, because commonmark calls itself for each level of the document.
2. `HtmlCleaner` reads the HTML with jsoup and keeps the tags and attributes of a list.
   `UrlResolver` checks each link and image.
3. `MarkdownPreview` replaces the body of the page in the browser of SWT, so that the scroll
   position is kept. `js/preview.js` scrolls to a line.
4. `LinkOpener` opens a clicked link outside of the preview.
5. `IeHangWatchdog` frees the user interface, when the Internet Explorer hangs, see below.

What to know before a change:

* **The browser is Edge in RDi 9.8 and 9.9, the Internet Explorer in RDi 9.6.** `MarkdownPreview`
  creates Edge (WebView2), if SWT has `SWT.EDGE` and nobody set
  `org.eclipse.swt.browser.DefaultType`; without the WebView2 runtime it falls back to the Internet
  Explorer and writes a warning into the error log. JavaScript and CSS must work in both (ES5).
  Edge gets the empty page as the file `preview.html` in the state location of the plug-in, not as
  text: a page from `setText` is a `data:` page there, which may neither show images of files nor
  open links to files (no `changing` event). Edge scrolls to an anchor itself. It would resolve a
  relative link of a document without a file (e.g. a revision from the history of Git) against the
  page and open another file: `UrlResolver` removes such links. A missing WebView2 runtime can be
  simulated with
  `-Dorg.eclipse.swt.browser.EdgeDir=<folder that does not exist>` in the launch configuration.
* **Never put an `SWTError` into the error log.** Eclipse then asks the user to exit the workbench
  ("Internal Error"). Log its message, or wrap it as the cause of another exception.
* **The Internet Explorer can hang the user interface.** Sometimes it loops forever in
  `CGwndPaintRequest::YieldToMessages` of `mshtml.dll`, while it waits for a paint of its hidden
  window `Internet Explorer_Hidden`, which never comes. The thread of the user interface then stays
  in the native call `OS.DispatchMessageW` (SWT of RDi 9.6) or `OS.DispatchMessage` (RDi 9.8 and
  9.9) and uses a whole CPU core, mostly in the kernel. Discarding the pending paint of the hidden
  window ends the loop. `IeHangWatchdog` does this, as long as a preview shows the Internet Explorer:
  if the thread of the user interface did not run its heartbeat for 3 seconds, stays in this native
  call and the hidden window waits for a paint in 5 of 6 checks, one per second. It writes a warning
  into the error log, also once, if it cannot run with the SWT of the RDi. `IeHangDetector` makes the
  decision, `Win32Windows` calls Windows with the internal classes of SWT by reflection. Both depend
  on internal names of SWT, which differ between RDi 9.6, 9.8 and 9.9: check them, when SWT changes.
  The watchdog changes no window of another process or thread.
* **Do not raise `MAX_DEPTH` in `HtmlCleaner`.** The Internet Explorer ends the process of RDi at
  600 or more levels of nested tags, without an exception. The limit of 200 can reach almost 400
  levels in tables.
* **Documents can come from others.** Everything that reaches the browser goes through
  `HtmlCleaner` and `UrlResolver`. A path must never lead to another server, because Windows would
  send the credentials of the user to it.
* **Tags without an end tag**, for example `<script>` in a sentence, must not hide the rest of the
  document. `HtmlCleaner` writes the tags of the GitHub rule *Disallowed Raw HTML* as text and masks
  `select`.

Known limits, which are accepted: text can be missing at the end of the preview after about 200 HTML
tags without an end tag that stand alone in their lines, and after about 100 lists that start with
`<SELECT>` and end with `</select>`.

### Libraries

They are in `lib` of the plug-in. Their licenses are named in [LICENSE](LICENSE).

| Library | Note |
|---|---|
| commonmark 0.21.0 with the extensions for tables, strikethrough, task lists and heading anchors | the last version for Java 8 |
| jsoup 1.23.2 | runs with Java 8 |

## Tests

| Launch configuration | Content |
|---|---|
| `Markdown Editor JUnit` | plain JUnit tests: HTML of the preview, URLs, tables, syntax coloring, message texts of both languages, decision of the watchdog of the Internet Explorer |
| `Markdown Editor Workbench Tests` | JUnit Plug-in Tests in a workbench of its own: pages, keys, links, also of a document without a file, images, scrolling, focus, hidden window of the Internet Explorer and start and end of its watchdog |

Run both launch configurations in RDi 9.6, 9.8 and 9.9.

## Update site

Build it in RDi 9.6, the oldest supported version. The repository must lie directly in the
workspace folder, because the build searches the projects there.

1. Set the new version in `build.version` of
   `build/Markdown Editor Build/build/build.properties`. RDi does not offer an update with an
   unchanged version.
2. Run the target `build` with the launch configuration `Markdown Editor Build build.xml`. It
   writes the version into `MANIFEST.MF`, `feature.xml` and `site.xml`, and empties the update site.
3. Choose *PDE Tools > Build Site* in the context menu of `site.xml`.
4. Run the target `createGitHubFiles`. It creates the web pages, the update site and its ZIP file in
   `build/Markdown Editor Build/upload`. The ZIP file is in the subfolder `sf-files`, for a beta
   version in `sf-files/beta-version`.
5. Run the target `uploadGitHubFiles`. It replaces the files in `docs` of the repository
   `markdown-editor`, for a beta version those in `docs/beta-version` and the web pages.

The built files are not in Git of this repository.

## Release

A release version ends with `.r`, a beta version with `.bNNN`.

1. Build the update site with the release version, see [Update site](#update-site).
2. Commit `Prepare v<version>.` and push it. The workflow `.github/workflows/tag-release.yml` tags
   the commit with `v<version>`.
3. Commit `Release v<version>.` in the repository `markdown-editor` and push it within 30 minutes.
   GitHub Pages publishes the update site, and the workflow `release.yml` tags the commit and creates
   the GitHub release with the ZIP file.

The workflow `.github/workflows/mirror-release.yml` copies this release into this repository.

## Shared build.xml

`build.xml` is shared with the other tools-400 plug-ins and must stay byte-identical: change it in
all of them or not at all. The settings of this plug-in are in `build.properties`. It has no help and
no manual.
