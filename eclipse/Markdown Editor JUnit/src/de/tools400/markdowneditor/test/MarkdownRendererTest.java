/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.URI;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import de.tools400.markdowneditor.preview.MarkdownRenderer;
import de.tools400.markdowneditor.preview.UrlResolver;

public class MarkdownRendererTest {

    private static final URI BASE_URI = URI.create("file:/C:/my%20project/README.md");

    @Test
    public void testTable() {
        String html = render("| A | B |\n|---|--:|\n| 1 | `2` |\n");
        assertContains(html, "<th>A</th>");
        assertContains(html, "<th align=\"right\">B</th>");
        assertContains(html, "<td align=\"right\"><code>2</code></td>");
    }

    @Test
    public void testGitHubExtensions() {
        assertContains(render("- [x] Done"), "<input checked disabled type=\"checkbox\">");
        assertContains(render("~~old~~"), "<del>old</del>");
        assertContains(render("```java\nint a;\n```"), "<pre data-line=\"0\"><code>int a;\n</code></pre>");
        assertContains(render("## Größe & Farbe"), "<h2 id=\"größe--farbe\" data-line=\"0\">Größe &amp; Farbe</h2>");
    }

    @Test
    public void testUrls() {
        assertContains(render("![a](images/b.png)"), "src=\"file:///C:/my%20project/images/b.png\"");
        assertContains(render("[a](../b.md#c)"), "href=\"file:///C:/b.md\"");
        assertContains(render("[a](#c)"), "href=\"#c\"");
        assertContains(render("[a](https://b.de/c?d=1&e=2)"), "href=\"https://b.de/c?d=1&amp;e=2\"");
        assertContains(render("<p align=\"center\"><img src=\"b.png\" width=\"50%\"></p>"),
            "<p align=\"center\"><img src=\"file:///C:/my%20project/b.png\" width=\"50%\"></p>");
        assertContains(new MarkdownRenderer().render("![a](b.png)", null), "src=\"b.png\"");
    }

    /**
     * A document without a file, e.g. a revision of the history of Git: Edge
     * would resolve a relative link against the page of the preview.
     */
    @Test
    public void testLinksWithoutBase() {
        UrlResolver resolver = new UrlResolver(null);
        for (String link : new String[] { "other.md", "../other.md", "../../../README.md", "/other.md", "sub/x.md#a" }) {
            assertNull(link, resolver.resolveLink(link));
        }
        assertEquals("#a", resolver.resolveLink("#a"));
        assertEquals("https://b.de/c", resolver.resolveLink("https://b.de/c"));
        assertEquals("b.png", resolver.resolveImage("b.png"));
        assertContains(new MarkdownRenderer().render("[a](../other.md)", null), "<a>a</a>");
    }

    /** The preview scrolls to the lines of the source. */
    @Test
    public void testLines() {
        String html = render("# A\n\nText\nText\n\n- B\n- C\n\n| D |\n|---|\n| E |\n\n```\nF\n```\n\n> G\n");
        StringBuilder lines = new StringBuilder();
        Matcher matcher = Pattern.compile("<(\\w+)[^>]* data-line=\"(\\d+)\"").matcher(html);
        while (matcher.find()) {
            lines.append(matcher.group(1)).append(matcher.group(2)).append(' ');
        }
        assertEquals("h10 p2 ul5 li5 li6 tr8 tr10 pre12 blockquote16 p16 ", lines.toString());
    }

    @Test
    public void testNoScripts() {
        for (String markdown : new String[] { "<script>alert(1)</script>", "a <script src='b.js'></script>", "<iframe src=\"b.html\"></iframe>",
            "<img src=\"a.png\" onerror=\"alert(1)\">", "<a href=\"javascript:alert(1)\">a</a>", "<a href=\"java&#115;cript:alert(1)\">a</a>",
            "<a href=\"javascript&colon;alert(1)\">a</a>", "<a href=\"java\tscript:alert(1)\">a</a>", "[a](javascript:alert(1))",
            "![a](javascript:alert(1))", "<object data=\"a\"></object>", "<div style=\"behavior:url(a)\">a</div>", "<svg onload=alert(1)>",
            "<img src=x onerror=alert(1)//", "<a href='a\" onclick=\"alert(1)'>a</a>" }) {
            String html = render(markdown).toLowerCase();
            for (String forbidden : new String[] { "<script", "<iframe", "<object", "<svg", " onerror=\"", " onclick=\"", " style=", "href=\"java",
                "src=\"java" }) {
                assertFalse(markdown + " -> " + html, html.contains(forbidden));
            }
        }
    }

    /**
     * Without a click no server may be connected, whatever the document
     * contains: each URL is either one of the web or a file on the drive of the
     * document.
     */
    @Test
    public void testNoShares() {
        for (String url : new String[] { "//server/share/a.png", "\\\\server\\share\\a.png", "/\\server\\share\\a.png", "/&#47;server/share/a.png",
            "/&#92;server/share/a.png", "/&#x2f;server/share/a.png", "/&sol;server/share/a.png", "/&#47server/share/a.png",
            "&#47;&#47;server/share/a.png", "/&#9;/server/share/a.png", "/%2Fserver/share/a.png", "/%5Cserver/share/a.png",
            "%2F%2Fserver/share/a.png", "/..//server/share/a.png", "..//..//..//server/share/a.png", "/%2e%2e//server/share/a.png",
            "/&#37;2Fserver/share/a.png", "file://server/share/a.png", "file:////server/share/a.png", "&#102;ile://server/share/a.png",
            "/&amp;#47;server/share/a.png" }) {
            for (String document : new String[] { "<img src=\"" + url + "\">", "<a href=\"" + url + "\">a</a>", "![a](<" + url + ">)",
                "[a](<" + url + ">)" }) {
                Matcher matcher = Pattern.compile("(?:src|href)=\"([^\"]*)\"").matcher(render(document));
                while (matcher.find()) {
                    String result = matcher.group(1);
                    assertTrue(document + " -> " + result, result.startsWith("https://server/") || result.startsWith("file:///C:/"));
                    // The browser would decode anything else once more
                    assertFalse(document + " -> " + result, result.replace("&amp;", "").contains("&"));
                }
            }
        }
    }

    /** A document on a share can use the files of this share. */
    @Test
    public void testDocumentOnShare() {
        for (String uri : new String[] { "file://server/share/docs/README.md", "file:////server/share/docs/README.md" }) {
            UrlResolver resolver = new UrlResolver(URI.create(uri));
            assertEquals("file://server/share/docs/a.png", resolver.resolveImage("a.png"));
            assertEquals("file://server/share/a.png", resolver.resolveImage("../../../../a.png"));
            assertEquals("file://server/share/other/a.png", resolver.resolveImage("//other/a.png".substring(1)));
            assertEquals("file://server/share/docs/größe%20%5B1%5D.md", resolver.resolveLink("gr%C3%B6%C3%9Fe [1].md#a"));
        }
    }

    /**
     * The locations are those, that the Internet Explorer returns for links.
     */
    @Test
    public void testLocationsOfBrowser() {
        assertEquals("/C:/x/größe [1].md", UrlResolver.getFilePath("file:///C:/x/gr%C3%B6%C3%9Fe%20%5B1%5D.md"));
        assertEquals("/C:/x/C#.md", UrlResolver.getFilePath("file:///C:/x/C%23.md"));
        assertEquals("/C:/x/a.md", UrlResolver.getFilePath("file:///C:/x/a.md?b=1#c"));
        assertEquals("//server/share/a.md", UrlResolver.getFilePath("file://server/share/a.md"));
        assertEquals("\\\\server\\share\\50%41 #1.md", UrlResolver.getFilePath("\\\\server\\share\\50%41 #1.md"));
        assertNull(UrlResolver.getFilePath("https://a.de/b.md"));
        assertNull(UrlResolver.getFilePath("mailto:a@b.de"));
    }

    /** Each of them could be searched up to the end of the text. */
    @Test(timeout = 5000)
    public void testIncompleteTags() {
        for (String part : new String[] { "<a b=", "<a b='", "<a ", "<source b=", "</a b=", "<!--", "<b" }) {
            String html = render("<div>\n" + String.join("", Collections.nCopies(20000, part)));
            assertTrue(part + ": " + html.length(), getDepth(html) <= 2 && html.length() < 100);
        }
        assertContains(render("<div>\na < b <b>c</b>"), "a &lt; b <b>c</b>");
    }

    /**
     * The Internet Explorer needs encoded characters in links and plain ones in
     * images, whatever the document contains.
     */
    @Test
    public void testSpecialCharacters() {
        for (String name : new String[] { "größe", "gr%C3%B6%C3%9Fe", "gr%F6%DFe", "grö%DFe", "gr%F6ße" }) {
            assertContains(render("[a](" + name + ".md)"), "href=\"file:///C:/my%20project/gr%C3%B6%C3%9Fe.md\"");
            assertContains(render("![a](" + name + ".png)"), "src=\"file:///C:/my%20project/größe.png\"");
            assertContains(render("<img src=\"" + name + ".png\">"), "src=\"file:///C:/my%20project/größe.png\"");
        }
        assertContains(render("![a](a[1].png)"), "/a%5B1%5D.png\"");
        assertContains(render("![a](a{b}.png)"), "/a%7Bb%7D.png\"");
        assertContains(render("![a](100%.png)"), "/100%25.png\"");
        assertContains(render("![a](<a b.png>)"), "/a%20b.png\"");
        assertContains(render("[a](C%23.md#top)"), "/C%23.md\"");
        assertContains(render("![a](a.png?raw=true)"), "/a.png\"");
        assertContains(render("<img src=\"R&amp;D.png\">"), "/R&amp;D.png\"");
        assertContains(render("[a](\uD83D\uDE00.md)"), "/%F0%9F%98%80.md\"");
    }

    /**
     * Too many levels end the process, in which the Internet Explorer runs. The
     * tags are those, that got around the limits of the first versions.
     */
    @Test(timeout = 60000)
    public void testNestedDocuments() {
        String[][] parts = { { "- ", "" }, { "> ", "" }, { "*a **b ", "c** d*" }, { "~~a *b ", "c* d~~" }, { "![", "](a)" }, { "<div>", "</div>" },
            { "<div>", "" }, { "<b>", "</b>" }, { "<ul><li>", "</li></ul>" }, { "<table><tr><td>", "" }, { "<table><td>", "" },
            { "<b><div></b>", "" }, { "<a><div></a>", "" }, { "<details>", "</details>" }, { "<tr><li><dd></tr>", "" },
            { "<thead><li><dd></thead>", "" }, { "<svg><a>", "" }, { "<object><a>", "" } };
        for (String[] part : parts) {
            for (int count : new int[] { 40, 201, 500 }) {
                String html = render((part[0].startsWith("<") ? "<div>" : "") + nest(part, count));
                assertNotNull(part[0] + " x " + count, html);
                assertTrue(part[0] + " x " + count + ": " + getDepth(html), getDepth(html) <= 200);
            }
        }

        // One of the libraries can give up, but must not harm the caller
        for (String[] part : parts) {
            for (int count : new int[] { 1500, 10000 }) {
                String html = render((part[0].startsWith("<") ? "<div>" : "") + nest(part, count));
                assertTrue(part[0] + " x " + count, html == null || getDepth(html) <= 200);
            }
        }
        render(nest(new String[] { "- ", "" }, 50000));
        render("<div>" + nest(new String[] { "<p><b><div>", "" }, 1000));
    }

    /** All tags of the page are closed, except for those without a content. */
    private int getDepth(String someHtml) {
        int depth = 0;
        int maximum = 0;
        Matcher matcher = Pattern.compile("<(/?)(\\w+)").matcher(someHtml);
        while (matcher.find()) {
            if (!matcher.group(2).matches("br|hr|img|input")) {
                depth += matcher.group(1).isEmpty() ? 1 : -1;
                maximum = Math.max(maximum, depth);
            }
        }
        assertEquals("All tags are closed", 0, depth);
        return maximum;
    }

    /** Long documents are not nested, also with the HTML of old documents. */
    @Test
    public void testLongDocuments() {
        for (String part : new String[] { "<div><p align=\"center\">a</p></div>\n\n", "<br>a<img src=\"a.png\">\n\n", "a<br>**b**\n", "<p>a\n\n",
            "<a name=\"b\">\n\n# B\n\n", "## <a name=\"b\"/>a\n\n", "<a name=\"b\"/> a\n\n", "## <span id=\"b\"/>a\n\n", "<ul><li>a<li>b</ul>\n\n",
            "<table><tr><td>a<td>b<tr><td>c</table>\n\n", "<dl><dt>a<dd>b<dt>c<dd>d</dl>\n\n", "<div><p>a</div>\n\n",
            "| A | B |\n|---|---|\n| 1 | 2 |\n\n", "- a\n  - b\n\n" }) {
            String html = render(String.join("", Collections.nCopies(1000, part)));
            assertNotNull(part, html);
            int letters = 0;
            for (Matcher matcher = Pattern.compile("[>\\s]a").matcher(html); matcher.find();) {
                letters++;
            }
            assertTrue(part + ": " + letters, part.contains("a\n") || part.contains(">a") || part.contains(" a") ? letters >= 1000 : true);
        }
        for (String start : new String[] { "<table>", "<ul>", "<dl>" }) {
            String row = "<table>".equals(start) ? "<tr><th>a<td>b\n" : "<ul>".equals(start) ? "<li><p>a\n" : "<dt>a<dd>b\n";
            assertTrue(start, getDepth(render(start + String.join("", Collections.nCopies(3000, row)))) < 10);
        }
    }

    @Test
    public void testInterruptedThread() {
        Thread.currentThread().interrupt();
        String html = render("# A");
        assertTrue("The interrupt is kept", Thread.interrupted());
        assertNotNull(html);
    }

    private String nest(String[] aPart, int aDepth) {
        return String.join("", Collections.nCopies(aDepth, aPart[0])) + "x" + String.join("", Collections.nCopies(aDepth, aPart[1]));
    }

    @Test
    public void testLinksWithoutTarget() {
        for (String markdown : new String[] { "[a]()", "[a](C:/temp/x.txt)", "[a](file:///C:/temp/x.txt)", "<a href=\"\">a</a>",
            "<a href=\" \">a</a>" }) {
            assertFalse(markdown, render(markdown).contains("href"));
        }
    }

    /** The usual HTML of README files. */
    @Test
    public void testHtml() {
        assertHtml("a<br/>b", "<p data-line=\"0\">a<br>b</p>");
        assertHtml("a<!-- <script> -->b", "<p data-line=\"0\">ab</p>");
        assertHtml("<p align=\"center\"><a href=\"https://a.de\"><img src=\"https://a.de/b.svg\" alt=\"c\" width=\"200\"></a></p>",
            "<p align=\"center\"><a href=\"https://a.de\"><img src=\"https://a.de/b.svg\" alt=\"c\" width=\"200\"></a></p>");
        assertHtml("<picture><source srcset=\"a.png\"><img src=\"https://a.de/b.png\"></picture>",
            "<p data-line=\"0\"><img src=\"https://a.de/b.png\"></p>");
        assertHtml("<kbd>A</kbd> H<sub>2</sub>O", "<p data-line=\"0\"><kbd>A</kbd> H<sub>2</sub>O</p>");
        assertHtml("<table><tr><td>a<td colspan=2>b</table>", "<table><tbody><tr><td>a</td><td colspan=\"2\">b</td></tr></tbody></table>");
        assertHtml("a &amp; b < c", "<p data-line=\"0\">a &amp; b &lt; c</p>");
        assertHtml("`List<String>`", "<p data-line=\"0\"><code>List&lt;String&gt;</code></p>");
        // As on GitHub only the text of an unknown tag is displayed
        assertHtml("a <version>b</version>", "<p data-line=\"0\">a b</p>");

        // The end tag is in another block of the document
        String details = render("<details open><summary>a</summary>\n\n**b**\n\n</details>\n\nc");
        assertContains(details, "<details open><summary>a</summary>");
        assertTrue(details, details.indexOf("<strong>b</strong>") < details.indexOf("</details>"));
        assertTrue(details, details.indexOf("</details>") < details.indexOf(">c</p>"));
    }

    /**
     * Tags in a sentence, whose end tag is missing: the rest of the document
     * must be displayed. GitHub displays the first ones and leaves out the
     * others.
     */
    @Test
    public void testTagsInText() {
        String rest = "\n\n## Next\n\n| a |\n|---|\n| b |\n\nEnd\n";
        for (String tag : new String[] { "title", "textarea", "style", "xmp", "iframe", "noembed", "noframes", "script", "plaintext", "SCRIPT" }) {
            assertRest(render("After the <" + tag + "> tag." + rest), "After the &lt;" + tag + "&gt; tag.</p>");
            assertRest(render("After the </" + tag + "> tag." + rest), "After the &lt;/" + tag + "&gt; tag.</p>");
        }
        for (String tag : new String[] { "select", "option", "template", "svg", "math", "object", "button", "form", "noscript", "video", "foo",
            "kbd" }) {
            assertRest(render("After the <" + tag + "> tag." + rest), " tag.");
        }

        assertContains(render("<style>\nh2 { color: red; }\n</style>\n\n## Next\n"), "&lt;style&gt;\nh2 { color: red; }\n&lt;/style&gt;");
        assertHtml("`<script>`", "<p data-line=\"0\"><code>&lt;script&gt;</code></p>");
    }

    /** In attributes such tags are text and must not be changed. */
    @Test
    public void testTagsInAttributes() {
        for (String tag : new String[] { "title", "script", "/script", "select", "/select", "SELECT", "select-name" }) {
            String text = "The &lt;" + tag + "&gt; tag";
            assertContains(render("<img src=\"a.png\" alt=\"The <" + tag + "> tag\">"), "alt=\"" + text + "\"");
            assertContains(render("A <a href=\"https://a.de/\" title='The <" + tag + "> tag'>link</a>"), "title=\"" + text + "\"");
            assertEquals(render("<a href=\"https://a.de/?q=&lt;" + tag + "&gt;\">link</a>"),
                render("<a href=\"https://a.de/?q=<" + tag + ">\">link</a>"));
        }
    }

    /** Names, which only start like such a tag, are unknown tags. */
    @Test
    public void testNamesLikeTags() {
        for (String tag : new String[] { "title-of-page", "script-name", "select-name", "styles" }) {
            assertHtml("a <" + tag + "> b", "<p data-line=\"0\">a  b</p>");
        }
    }

    private void assertRest(String someHtml, String aText) {
        assertContains(someHtml, aText);
        assertContains(someHtml, ">Next</h2>");
        assertContains(someHtml, "<td>b</td>");
        assertContains(someHtml, ">End</p>");
    }

    /** The browser would need a minute to display it. */
    @Test
    public void testTablesExceedLimit() {
        assertNull(render("<div>" + nest(new String[] { "<table>x<a><code></table>x", "" }, 1000)));
    }

    /** The browser would need minutes for such cells. */
    @Test
    public void testLargeSpans() {
        String html = render(
            "<table><tr><td colspan=\"1000\" rowspan=\"60000\">a<td colspan=\"-1\">b<td colspan=\"x\">c<td rowspan=\"100\">d</table>");
        assertContains(html, "<tr><td>a</td><td>b</td><td>c</td><td rowspan=\"100\">d</td></tr>");
    }

    private void assertHtml(String someMarkdown, String anExpectation) {
        assertEquals(someMarkdown, anExpectation, render(someMarkdown).trim());
    }

    private String render(String someMarkdown) {
        return new MarkdownRenderer().render(someMarkdown, BASE_URI);
    }

    private void assertContains(String aText, String aPart) {
        assertTrue("Expected: " + aPart + "\nActual: " + aText, aText.contains(aPart));
    }
}
