// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>

package org.luwrain.web;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Smoke test that verifies the JavaFX platform can start in headless mode
 * using the Monocle glass implementation.
 */
public class MonocleSmokeTest
{
    static private boolean platformStarted = false;

    @BeforeAll
    static void startPlatform()
    {
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        System.setProperty("java.awt.headless", "true");

        Platform.startup(() -> {});
        platformStarted = true;
    }

    @AfterAll
    static void stopPlatform()
    {
        if (platformStarted)
            Platform.exit();
    }

    @Test
    public void runsOnFxThread()
    {
        final var ran = new AtomicBoolean(false);
        final var latch = new CountDownLatch(1);

        Platform.runLater(() ->
        {
            ran.set(true);
            latch.countDown();
        });

        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "The JavaFX application thread did not execute the task");
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            fail("Interrupted while waiting for the JavaFX application thread", e);
        }

        assertTrue(ran.get(), "The task on the JavaFX application thread was not executed");
    }
}

