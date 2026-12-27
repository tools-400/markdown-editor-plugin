/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

/**
 * Cleans the page of a document, which can contain any HTML. The library jsoup
 * reads it like a browser and writes it again with the tags and attributes for
 * the layout only.
 */
final class HtmlCleaner {

    /**
     * Levels of nested tags. The parser puts deeper ones side by side, except
     * for some in tables. With the stack of RDi the Internet Explorer ends the
     * process at 600 levels or more: do not raise the value.
     */
    private static final int MAX_DEPTH = 200;

    /**
     * Tags, after which a parser reads everything up to their end tag as plain
     * text. Without an end tag, e.g. in a sentence about them, the rest of the
     * document would be lost. Therefore they are displayed as text, like on
     * GitHub (GitHub Flavored Markdown, "Disallowed Raw HTML").
     */
    private static final Pattern TEXT_TAG = Pattern
        .compile("(?i)<(?=/?(?:title|textarea|style|xmp|iframe|noembed|noframes|script|plaintext)(?:[\\s/>]|$))"); //$NON-NLS-1$

    /**
     * The "e" of a tag "select", after which the parser would drop headings and
     * tables. Written as character reference, it makes the tag an unknown one,
     * which is left out. In attributes the reference is the letter again.
     */
    private static final Pattern SELECT_TAG = Pattern.compile("(?i)(?<=</?s)e(?=lect(?:[\\s/>]|$))"); //$NON-NLS-1$

    /** Larger cells of a table can take the browser minutes. */
    private static final int MAX_SPAN = 100;

    private static final Safelist LAYOUT = new Safelist()
        .addTags("a", "b", "blockquote", "br", "center", "code", "dd", "del", "details", "div", "dl", "dt", "em", "h1", "h2", "h3", "h4", "h5", "h6", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$ //$NON-NLS-11$ //$NON-NLS-12$ //$NON-NLS-13$ //$NON-NLS-14$ //$NON-NLS-15$ //$NON-NLS-16$ //$NON-NLS-17$ //$NON-NLS-18$ //$NON-NLS-19$
            "hr", "i", "img", "input", "ins", "kbd", "li", "ol", "p", "pre", "s", "samp", "small", "span", "strong", "sub", "summary", "sup", "table", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$ //$NON-NLS-11$ //$NON-NLS-12$ //$NON-NLS-13$ //$NON-NLS-14$ //$NON-NLS-15$ //$NON-NLS-16$ //$NON-NLS-17$ //$NON-NLS-18$ //$NON-NLS-19$
            "tbody", "td", "tfoot", "th", "thead", "tr", "tt", "u", "ul", "var") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$
        .addAttributes(":all", "align", "data-line", "id", "title").addAttributes("a", "href", "name").addAttributes("details", "open") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$
        .addAttributes("img", "alt", "height", "src", "width").addAttributes("input", "checked", "disabled", "type").addAttributes("ol", "start") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$ //$NON-NLS-11$
        .addAttributes("table", "border", "width").addAttributes("td", "colspan", "height", "rowspan", "valign", "width") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$
        .addAttributes("th", "colspan", "height", "rowspan", "valign", "width").addEnforcedAttribute("input", "disabled", "disabled") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$
        .addEnforcedAttribute("input", "type", "checkbox"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    private HtmlCleaner() {
    }

    /**
     * Cleans a page.
     *
     * @param someHtml - HTML of the renderer with the HTML of the document
     * @param anUrlResolver - checks the URLs
     * @return HTML for the body of a page, or <code>null</code>, if it is
     *         nested too deeply
     */
    static String clean(String someHtml, UrlResolver anUrlResolver) {

        String html = maskSelect(TEXT_TAG.matcher(someHtml).replaceAll("&lt;")); //$NON-NLS-1$

        Document page = new Cleaner(LAYOUT).clean(Parser.htmlParser().setMaxDepth(MAX_DEPTH).parseInput("<body>" + html, "")); //$NON-NLS-1$ //$NON-NLS-2$
        if (getDepth(page) > MAX_DEPTH) {
            return null;
        }

        for (Element link : page.select("a[href]")) { //$NON-NLS-1$
            setAttribute(link, "href", anUrlResolver.resolveLink(link.attr("href"))); //$NON-NLS-1$ //$NON-NLS-2$
        }
        for (Element image : page.select("img[src]")) { //$NON-NLS-1$
            setAttribute(image, "src", anUrlResolver.resolveImage(image.attr("src"))); //$NON-NLS-1$ //$NON-NLS-2$
        }
        for (Element cell : page.select("[colspan], [rowspan]")) { //$NON-NLS-1$
            limit(cell, "colspan"); //$NON-NLS-1$
            limit(cell, "rowspan"); //$NON-NLS-1$
        }

        page.outputSettings().prettyPrint(false);
        return page.body().html();
    }

    /** In tables the limit of the parser can be exceeded. */
    private static int getDepth(Document aPage) {
        int[] maximum = new int[1];
        aPage.body().traverse((node, depth) -> maximum[0] = Math.max(maximum[0], depth));
        return maximum[0];
    }

    private static String maskSelect(String someHtml) {
        StringBuffer html = new StringBuffer();
        Matcher letter = SELECT_TAG.matcher(someHtml);
        while (letter.find()) {
            letter.appendReplacement(html, "&#" + (int)letter.group().charAt(0) + ";"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return letter.appendTail(html).toString();
    }

    private static void setAttribute(Element anElement, String aName, String aValue) {
        if (aValue == null) {
            anElement.removeAttr(aName);
        } else {
            anElement.attr(aName, aValue);
        }
    }

    private static void limit(Element aCell, String aName) {
        if (aCell.hasAttr(aName) && !aCell.attr(aName).matches("[1-9][0-9]?|" + MAX_SPAN)) { //$NON-NLS-1$
            aCell.removeAttr(aName);
        }
    }
}
