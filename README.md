# Markdown Editor

*Editor with preview for Markdown files in RDi.*

Markdown Editor is a plug-in for IBM Rational Developer for i (RDi). It opens Markdown files, for
example the `README.md` of a project, with the source and the preview side by side, and it helps to
edit tables.

## Features

* **Three pages**: *Source*, *Split* and *Preview*. The page *Split* shows the source and the
  preview together, beside or below each other. The preview follows the source while you type and
  scroll.
* **Syntax coloring** of headings, code, links, lists, quotes and tables, also in the dark theme.
* **Tables**: *Tab* moves to the next cell, adds a new row after the last one and formats the whole
  table.
* **Preview in the style of GitHub** with tables, task lists, strikethrough text, anchors of
  headings and the usual HTML tags.
* **Safe preview**: a document cannot run scripts, open a file with another program without asking
  you or connect to other network shares.
* The editor is available in English and German.

## Requirements

* RDi 9.6.0.13 or later, 9.8 or 9.9.

## Installation

1. Download the ZIP file of the update site from the
   [latest release](https://github.com/tools-400/markdown-editor-plugin/releases/latest). Do not
   unpack it.
2. Choose *Help > Install New Software...* in RDi.
3. Click *Add...* and *Archive...*, and select the ZIP file.
4. Select *Markdown Editor*, finish the wizard and restart RDi.

There is no update site on the web, therefore *Help > Check for Updates* does not find a new
version. Install it from its ZIP file in the same way.

## Usage

How to work with the editor and what the preview displays: [USAGE.md](USAGE.md).

## For developers

How the plug-in works internally, how to run the tests and how to build the update site:
[DEVELOPMENT.md](DEVELOPMENT.md).

## Liability

This software is free and provided without warranty. You use it at your own risk: test it with
non-critical data first, and back up your data before you use it. The [license](LICENSE) applies in
addition.
