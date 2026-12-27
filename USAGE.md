# Markdown Editor – Usage

How to edit Markdown files and what the preview displays. For what Markdown Editor is for and how to
install it, see [README.md](README.md).

Markdown Editor is the default editor of files with the extension `.md`, `.markdown`, `.mdown` and
`.mkd`. If RDi opens them with another editor, choose *Open With > Markdown Editor* in the context
menu of the file. RDi remembers the choice for this file.

## Pages

The tabs at the bottom of the editor switch between three pages:

| Page | Content |
|---|---|
| *Source* | the text with syntax coloring |
| *Split* | the source and the preview |
| *Preview* | the preview only |

A new editor starts with the page that you selected last.

The button beside the tabs sets the arrangement of the page *Split*:

* *Automatic*: beside each other if the editor is wide enough for about 140 characters, otherwise
  one above the other.
* *Side by Side*
* *One above the Other*

Drag the line between the two halves to change their size. RDi keeps the arrangement and the size.

The preview is updated as soon as you stop typing, and it scrolls with the source. The source does
not follow the preview.

## Tables

In a table, *Tab* and *Shift+Tab* move from cell to cell and format the whole table: each column
gets the same width in all rows, and missing cells are added.

| Key | Effect |
|---|---|
| *Tab* | selects the next cell; after the last cell it adds a new row |
| *Shift+Tab* | selects the previous cell |

*Edit > Undo* takes back a change of the table in one step.

* Each line of the table must start with a pipe (`|`), and the second line must be the one with the
  dashes, for example `|---|---|`.
* Colons in the line with the dashes align the text of the column: `:--` left, `:-:` centered, `--:`
  right.
* A cell with more than 80 characters makes the other cells of its column only 80 characters wide.
* In code blocks between lines of backticks or tildes, with several selected lines and outside of
  tables, the keys work as usual.

## Preview

The preview displays the document in the style of GitHub. You can select and copy text, but not
change it.

**Links:**

* A web page opens in the browser of your system, a mail address in your mail program.
* A file opens in its editor in RDi. If its editor is a program outside of RDi, you are asked first.
* `#heading` scrolls to a heading of the document. The anchor of a link to another file is ignored.

**HTML:** the usual tags for the layout are displayed, for example `<table>`, `<details>`, `<img>`,
`<kbd>` and `<sub>`. Tags such as `<script>` and `<style>` appear as text like on GitHub and are not
executed. Other tags are left out, but not their text.

**Protection against documents of others:** links and images can only lead to web pages, mail
addresses and files on the drive or the network share of the document. Images of web pages are
loaded from the internet when the preview is displayed.

## Colors

*Window > Preferences > General > Appearance > Colors and Fonts > Markdown Editor* has the colors of
the source. They have other default values in the dark theme. The preview is always light.

## Limitations

* The preview does not know footnotes, alerts such as `[!NOTE]`, emojis such as `:smile:` and
  Mermaid diagrams. They appear as plain text or as code.
* A plain web address does not become a link. Write it in angle brackets, `<https://...>`, or as
  `[text](https://...)`.
* If a document is nested too deeply, a message is displayed instead of the preview.
* If about 200 HTML tags without an end tag stand alone in their lines, text can be missing at the
  end of the preview.
* Lines with more than 10,000 characters have no syntax coloring outside of code blocks.
