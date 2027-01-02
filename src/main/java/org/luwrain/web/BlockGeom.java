// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>
// Copyright 2015-2016 Roman Volovodov <gr.rPman@gmail.com>

package org.luwrain.web;

import java.util.Arrays;
import java.util.List;

import static org.luwrain.util.RangeUtils.intersects;

/**
 * Arranges rectangular text blocks vertically so that horizontally
 * overlapping blocks do not visually overlap.
 *
 * <p>This is the vertical layout engine used after line building. Each
 * block is assumed to carry its source rectangle as {@code left},
 * {@code right}, {@code top}, and {@code height}. The engine:</p>
 *
 * <ol>
 *   <li>sorts blocks by {@code top} and then by {@code left};</li>
 *   <li>builds a matrix that records, for every pair of horizontally
 *       overlapping blocks, the vertical gap between their source tops;</li>
 *   <li>walks the sorted blocks and pushes lower blocks down when needed.</li>
 * </ol>
 *
 * <p>The result is stored directly in the supplied {@link Block} objects:
 * their {@code top} fields are updated in place. Blocks are never removed,
 * created, or horizontally moved.</p>
 *
 * <p>This class is not thread-safe. A single instance is intended to be
 * used once from the same thread that owns the blocks.</p>
 */
public final class BlockGeom
{
    /**
     * The blocks in sorted order. This array is the same set of objects
     * that was supplied to the constructor.
     */
    public final Block[] blocks;

    /**
     * Number of blocks being arranged.
     */
    private final int count;

    /**
     * Vertical distance matrix. A value of {@code -1} means that the two
     * blocks are horizontally independent. Other values are non-negative
     * distances derived from the source top positions.
     */
    private int[][] matrix = null;

    /**
     * Creates a vertical layout engine for the supplied blocks.
     *
     * @param blocks the blocks to arrange; must not be {@code null}
     */
    public BlockGeom(List<? extends Block> blocks)
    {
	if (blocks == null)
	    throw new NullPointerException("blocks can't be null");
	this.blocks = blocks.toArray(new Block[blocks.size()]);
	this.count = blocks.size();
    }

    /**
     * Arranges the blocks vertically.
     *
     * <p>This method sorts the blocks, builds the horizontal overlap
     * matrix, and then moves lower blocks down wherever they would
     * otherwise visually overlap a block above them.</p>
     */
    public void process()
    {
	Arrays.sort(blocks);
	buildMatrix();
	for (int i = 0; i < count; i++)
	    for (int j = i + 1; j < count; j++)
	    {
		final Block b1 = blocks[i];
		final Block b2 = blocks[j];
		final int space = matrix[i][j];
		if (space < 0)
		    continue;
		b2.top = Math.max(b2.top, b1.top + b1.height + space - 1);
	    }
    }

    /**
     * Builds the horizontal overlap distance matrix.
     *
     * <p>For each ordered pair {@code (i, j)} with {@code i < j} the
     * method checks whether the two source rectangles intersect
     * horizontally. If they do, it stores:</p>
     *
     * <ul>
     *   <li>{@code 1} when both blocks have the same top edge;</li>
     *   <li>{@code blocks[j].top - blocks[i].top} otherwise.</li>
     * </ul>
     *
     * <p>Pairs that do not intersect horizontally remain {@code -1}, which
     * means that the blocks are independent and no vertical adjustment is
     * required.</p>
     */
    private void buildMatrix()
    {
	this.matrix = new int[count][count];
	for (int i = 0; i < count; i++)
	    for (int j = 0; j < count; j++)
		matrix[i][j] = -1;
	for (int i = 0; i < count; i++)
	    for (int j = i + 1; j < count; j++)
	    {
		final Block b1 = blocks[i];
		final Block b2 = blocks[j];
		if (!intersects(b1.left, b1.right - b1.left,
				b2.left, b2.right - b2.left))
		    continue;
		if (b1.top == b2.top)
		    matrix[i][j] = 1; else
		    matrix[i][j] = b2.top - b1.top;
		assert matrix[i][j] >= 0;
	    }
    }

    /**
     * A rectangular block participating in the vertical layout.
     *
     * <p>Coordinates are integer text-grid coordinates. {@code top} is the
     * first line occupied by the block, {@code left} and {@code right} are
     * horizontal bounds, and {@code height} is the number of lines. The
     * natural ordering sorts by {@code top} first and then by
     * {@code left}.</p>
     */
    static public class Block implements Comparable<Block>
    {
	int left, right, top, height;

	@Override public int compareTo(Block b)
	{
	    if (top != b.top)
		return Integer.valueOf(top).compareTo(Integer.valueOf(b.top));
	    return Integer.valueOf(left).compareTo(Integer.valueOf(b.left));
	}
    }
}

