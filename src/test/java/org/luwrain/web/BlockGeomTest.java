// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>
// Copyright 2015-2016 Roman Volovodov <gr.rPman@gmail.com>

package org.luwrain.web;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import org.luwrain.web.BlockGeom.Block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class BlockGeomTest
{
    @Test
    public void sortsBlocksByTopAndThenByLeft()
    {
	final var geom = new BlockGeom(Arrays.asList(
	    new TestBlock(0, 10, 5, 2),
	    new TestBlock(20, 30, 0, 2),
	    new TestBlock(10, 15, 0, 2)
	));

	geom.process();

	assertNotNull(geom.blocks);
	assertEquals(3, geom.blocks.length);

	// Sorted by top first: both top=0 blocks come before top=5.
	assertEquals(10, geom.blocks[0].left);
	assertEquals(15, geom.blocks[0].right);
	assertEquals(0, geom.blocks[0].top);

	// Among equal tops, the block with smaller left comes first.
	assertEquals(20, geom.blocks[1].left);
	assertEquals(30, geom.blocks[1].right);
	assertEquals(0, geom.blocks[1].top);

	assertEquals(0, geom.blocks[2].left);
	assertEquals(10, geom.blocks[2].right);
	assertEquals(5, geom.blocks[2].top);
    }

    @Test
    public void leavesNonOverlappingBlocksUntouched()
    {
	final var geom = new BlockGeom(Arrays.asList(
	    new TestBlock(0, 10, 0, 5),
	    new TestBlock(20, 30, 0, 5)
	));

	geom.process();

	assertEquals(0, geom.blocks[0].top);
	assertEquals(0, geom.blocks[1].top);
    }

    @Test
    public void separatesOverlappingBlocksWithEqualTops()
    {
	final var geom = new BlockGeom(Arrays.asList(
	    new TestBlock(0, 10, 0, 5),
	    new TestBlock(5, 15, 0, 5)
	));

	geom.process();

	assertEquals(0, geom.blocks[0].top);
	assertEquals(5, geom.blocks[1].top);
    }

    @Test
    public void pushesLowerOverlappingBlockBelowTheUpperOne()
    {
	// The first block spans [10, 20], the second spans [5, 15].
	// They overlap on [10, 15], so the lower block must be moved down.
	final var geom = new BlockGeom(Arrays.asList(
	    new TestBlock(10, 20, 0, 5),
	    new TestBlock(5, 15, 2, 5)
	));

	geom.process();

	assertEquals(0, geom.blocks[0].top);
	assertEquals(6, geom.blocks[1].top);
    }

    @Test
    public void usesTheCorrectWidthOfTheSecondBlock()
    {
	// This is a regression test for the historical bug where the second
	// block width was computed as b2.right - b1.left. With that bug the
	// lower block [5, 15] was treated as [5, 10] and incorrectly
	// considered horizontally independent from [10, 20].
	final var geom = new BlockGeom(Arrays.asList(
	    new TestBlock(10, 20, 0, 5),
	    new TestBlock(5, 15, 2, 5)
	));

	geom.process();

	// Correctly detected overlap must push the second block down from
	// top=2 to top=6.
	assertEquals(6, geom.blocks[1].top);
    }

    @Test
    public void arrangesThreeMutuallyOverlappingBlocks()
    {
	// Source blocks:
	//   Z: left=1, right=5, top=1, height=5
	//   Y: left=3, right=5, top=1, height=5
	//   X: left=1, right=4, top=3, height=5
	final var geom = new BlockGeom(Arrays.asList(
	    new TestBlock(1, 4, 3, 5),
	    new TestBlock(3, 5, 1, 5),
	    new TestBlock(1, 5, 1, 5)
	));

	geom.process();

	// Sorted order: Z (left=1, top=1), Y (left=3, top=1), X (top=3).
	assertEquals(1, geom.blocks[0].left);
	assertEquals(5, geom.blocks[0].right);
	assertEquals(1, geom.blocks[0].top);
	assertEquals(5, geom.blocks[0].height);

	assertEquals(3, geom.blocks[1].left);
	assertEquals(5, geom.blocks[1].right);
	assertEquals(6, geom.blocks[1].top);
	assertEquals(5, geom.blocks[1].height);

	assertEquals(1, geom.blocks[2].left);
	assertEquals(4, geom.blocks[2].right);
	assertEquals(12, geom.blocks[2].top);
	assertEquals(5, geom.blocks[2].height);
    }

    static final class TestBlock extends Block
    {
	TestBlock(int left, int right, int top, int height)
	{
	    this.left = left;
	    this.right = right;
	    this.top = top;
	    this.height = height;
	}
    }
}

