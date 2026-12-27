/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.heading.anchor.HeadingAnchorExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.AttributeProvider;
import org.commonmark.renderer.html.HtmlRenderer;

/**
 * Converts a Markdown document to HTML. Tables, strikethrough text, task lists
 * and the anchors of headings are those of GitHub.
 */
public class MarkdownRenderer {

    private static final List<Extension> EXTENSIONS = Arrays.asList(TablesExtension.create(), StrikethroughExtension.create(),
        TaskListItemsExtension.create(), HeadingAnchorExtension.create());

    /**
     * The Java of IBM ignores it: then lists with more than 1,000 levels fail.
     */
    private static final long STACK_SIZE = 16L * 1024 * 1024;

    private final Parser parser = Parser.builder().extensions(EXTENSIONS).includeSourceSpans(IncludeSourceSpans.BLOCKS).build();

    /**
     * Converts a document. The library commonmark calls itself for each level
     * of the document. Therefore it runs in a thread with a stack of its own: a
     * stack overflow must not hit the thread of the user interface.
     *
     * @param someMarkdown - Markdown document
     * @param aBaseUri - URI of the document for its relative links and images,
     *        or <code>null</code>
     * @return HTML for the body of a page, whose blocks have the number of
     *         their line in the attribute <i>data-line</i>, or
     *         <code>null</code>, if the document is nested too deeply
     */
    public String render(String someMarkdown, URI aBaseUri) {

        FutureTask<String> task = new FutureTask<>(() -> convert(someMarkdown, aBaseUri));
        new Thread(null, task, "Markdown Preview", STACK_SIZE).start(); //$NON-NLS-1$

        boolean isInterrupted = false;
        try {
            while (true) {
                try {
                    return task.get();
                } catch (InterruptedException e) {
                    // The conversion always ends: the caller handles the
                    // interrupt
                    isInterrupted = true;
                }
            }
        } catch (ExecutionException e) {
            // A library gave up: only with documents, that nobody writes,
            // nested
            // hundreds of times
            return null;
        } finally {
            if (isInterrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private String convert(String someMarkdown, URI aBaseUri) {

        HtmlRenderer renderer = HtmlRenderer.builder().extensions(EXTENSIONS).attributeProviderFactory(context -> new LineAttributeProvider())
            .build();
        return HtmlCleaner.clean(renderer.render(parser.parse(someMarkdown)), new UrlResolver(aBaseUri));
    }

    /** Adds the number of the line to the blocks of the document. */
    private static class LineAttributeProvider implements AttributeProvider {

        private static final Set<String> TAGS = new HashSet<>(
            Arrays.asList("blockquote", "h1", "h2", "h3", "h4", "h5", "h6", "hr", "li", "ol", "p", "pre", "tr", "ul")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$ //$NON-NLS-11$ //$NON-NLS-12$ //$NON-NLS-13$ //$NON-NLS-14$

        @Override
        public void setAttributes(Node aNode, String aTagName, Map<String, String> someAttributes) {
            if (TAGS.contains(aTagName) && !aNode.getSourceSpans().isEmpty()) {
                someAttributes.put("data-line", Integer.toString(aNode.getSourceSpans().get(0).getLineIndex())); //$NON-NLS-1$
            }
        }
    }
}
