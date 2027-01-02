// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>

package org.luwrain.web;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import org.w3c.dom.Node;
import org.w3c.dom.html.HTMLDocument;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the WebKitGeom mapping between DOM nodes and their geometry.
 *
 * <p>The injection script is executed by WebKitGeom itself. These tests
 * therefore verify the complete contract: page load, script execution,
 * deserialization of the returned JavaScript structure, and lookup of a
 * known DOM node.</p>
 */
public class WebKitGeomTest extends JavaFxTestBase
{
    @Test
    public void returnsGeometryForKnownElements()
    {
        final var html = "<html><body><h1 id=\"target\">Hello Geometry</h1><p id=\"note\">Some text</p></body></html>";

        final var engineRef = new AtomicReference<WebEngine>();
        final var headingEntryRef = new AtomicReference<GeomEntry>();
        final var paragraphEntryRef = new AtomicReference<GeomEntry>();
        final var failureRef = new AtomicReference<Throwable>();
        final var latch = new CountDownLatch(1);

        Platform.runLater(() ->
        {
            try
            {
                final var view = new WebView();
                final var engine = view.getEngine();
                engineRef.set(engine);

                engine.getLoadWorker().stateProperty().addListener((observableValue, oldState, newState) ->
                {
                    if (newState == Worker.State.SUCCEEDED)
                    {
                        try
                        {
                            final var doc = (HTMLDocument) engine.getDocument();
                            final Node heading = doc.getElementById("target");
                            final Node paragraph = doc.getElementById("note");

                            assertNotNull(heading, "The heading element must exist in the test page");
                            assertNotNull(paragraph, "The paragraph element must exist in the test page");

                            final var geom = new WebKitGeom(engine);
                            headingEntryRef.set(geom.getEntry(heading));
                            paragraphEntryRef.set(geom.getEntry(paragraph));
                        }
                        catch (Throwable e)
                        {
                            failureRef.set(e);
                        }
                        finally
                        {
                            latch.countDown();
                        }
                    }
                    else if (newState == Worker.State.FAILED)
                    {
                        failureRef.set(engine.getLoadWorker().getException());
                        latch.countDown();
                    }
                });

                engine.loadContent(html);
            }
            catch (Throwable e)
            {
                failureRef.set(e);
                latch.countDown();
            }
        });

        try
        {
            assertTrue(latch.await(15, TimeUnit.SECONDS),
                       "The JavaFX application thread did not finish loading and scanning the page in time");
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            fail("Interrupted while waiting for the geometry scan", e);
        }

        assertNull(failureRef.get(), "The WebKitGeom scan must not fail");
        assertNotNull(engineRef.get(), "The WebEngine must be created on the JavaFX application thread");

        final var headingEntry = headingEntryRef.get();
        final var paragraphEntry = paragraphEntryRef.get();

        assertNotNull(headingEntry, "WebKitGeom must return an entry for the heading element");
        assertNotNull(paragraphEntry, "WebKitGeom must return an entry for the paragraph element");

        assertEquals("Hello Geometry", headingEntry.text, "The heading entry must carry the heading text content");
        assertEquals("Some text", paragraphEntry.text, "The paragraph entry must carry the paragraph text content");
    }

    @Test
    public void returnsNullForUnknownNode()
    {
        final var html = "<html><body><p>Only one paragraph</p></body></html>";

        final var engineRef = new AtomicReference<WebEngine>();
        final var unknownEntryRef = new AtomicReference<GeomEntry>();
        final var failureRef = new AtomicReference<Throwable>();
        final var latch = new CountDownLatch(1);

        Platform.runLater(() ->
        {
            try
            {
                final var view = new WebView();
                final var engine = view.getEngine();
                engineRef.set(engine);

                engine.getLoadWorker().stateProperty().addListener((observableValue, oldState, newState) ->
                {
                    if (newState == Worker.State.SUCCEEDED)
                    {
                        try
                        {
                            final var doc = (HTMLDocument) engine.getDocument();
                            final var paragraph = doc.getElementsByTagName("p").item(0);
                            assertNotNull(paragraph, "The paragraph element must exist in the test page");

                            // The paragraph element itself is collected, but
                            // its child text node is not, because the current
                            // injection walks only element nodes.
                            final Node textChild = paragraph.getFirstChild();
                            assertNotNull(textChild, "The paragraph must contain a text node");

                            final var geom = new WebKitGeom(engine);
                            unknownEntryRef.set(geom.getEntry(textChild));
                        }
                        catch (Throwable e)
                        {
                            failureRef.set(e);
                        }
                        finally
                        {
                            latch.countDown();
                        }
                    }
                    else if (newState == Worker.State.FAILED)
                    {
                        failureRef.set(engine.getLoadWorker().getException());
                        latch.countDown();
                    }
                });

                engine.loadContent(html);
            }
            catch (Throwable e)
            {
                failureRef.set(e);
                latch.countDown();
            }
        });

        try
        {
            assertTrue(latch.await(15, TimeUnit.SECONDS),
                       "The JavaFX application thread did not finish loading and scanning the page in time");
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            fail("Interrupted while waiting for the geometry scan", e);
        }

        assertNull(failureRef.get(), "The WebKitGeom scan must not fail");
        assertNotNull(engineRef.get(), "The WebEngine must be created on the JavaFX application thread");
        assertNull(unknownEntryRef.get(), "WebKitGeom must not return an entry for a node that was not collected");
    }
}

