// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>

package org.luwrain.web;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Smoke test that verifies a JavaFX WebView and its WebEngine can be created
 * in headless mode using the Monocle glass implementation.
 *
 * <p>Creating a WebView does not require a Stage or Scene. The JavaFX
 * platform only needs to be running, so this test intentionally keeps the
 * setup minimal.</p>
 */
public class WebViewSmokeTest
{
    static private boolean platformStarted = false;

    @BeforeAll
    static void startPlatform()
    {
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        System.setProperty("java.awt.headless", "true");

        Platform.startup(() ->
        {
        });
        platformStarted = true;
    }

    @AfterAll
    static void stopPlatform()
    {
        if (platformStarted)
            Platform.exit();
    }

    @Test
    public void createsWebViewAndEngine()
    {
        final var viewRef = new AtomicReference<WebView>();
        final var engineRef = new AtomicReference<WebEngine>();
        final var failureRef = new AtomicReference<Throwable>();
        final var latch = new CountDownLatch(1);

        Platform.runLater(() ->
        {
            try
            {
                final var view = new WebView();
                final var engine = view.getEngine();
                viewRef.set(view);
                engineRef.set(engine);
            }
            catch (Throwable e)
            {
                failureRef.set(e);
            }
            finally
            {
                latch.countDown();
            }
        });

        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS),
                       "The JavaFX application thread did not create the WebView in time");
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            fail("Interrupted while waiting for the JavaFX application thread", e);
        }

        assertNull(failureRef.get(), "WebView creation must not fail");
        assertNotNull(viewRef.get(), "The WebView must be created on the JavaFX application thread");
        assertNotNull(engineRef.get(), "The WebEngine must be created for the WebView");
    }
}

