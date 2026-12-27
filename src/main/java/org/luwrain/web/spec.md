# Web Blocks Package Specification

## Purpose

This package converts a web page into a set of rectangular text blocks with
coordinates, wrapping, and vertical layout. The blocks are intended to be
consumed by assistive or inspection tools, most importantly LUWRAIN Web
Inspector.

The package provides two independent implementations:

1. The WebKit implementation based on JavaFX WebEngine and DOM
   (packages org.luwrain.web and org.luwrain.web.chromite helpers).
2. The Chromite implementation based on Chrome DevTools Protocol
   (package org.luwrain.web.chromite).

The WebKit flow is the primary path:

1. WebKitBlocks.process(desiredWidth) starts collection.
2. WebKitBlocksCollector walks the DOM and produces WebKitBlock objects.
3. Each WebKitBlock gets its source geometry from WebKitGeom.
4. All blocks are rescaled to the desired width.
5. Each block builds its lines using WebKitBlockBase.buildLines().
6. BlockGeom arranges the blocks vertically so that horizontally
   overlapping blocks do not visually overlap.

The Chromite flow is a separate alternative driver:

1. Chromite connects to a running Chrome instance over CDP.
2. Chromite.getPage() executes page.js and deserializes the result
   into Elements and Element objects.

## Package Contents

### WebKitBlocks

Entry point of the WebKit implementation. It stores the WebEngine, the
document, the body, and the resulting blocks. Its process(desiredWidth)
method validates the width, collects blocks, computes the scale factor,
rescales the blocks, builds lines, runs BlockGeom, and returns the blocks.
It also enables the mutation observer injection so that the page can later
request an update through the webKitBlocks member.

### WebKitBlockBase

Base class for WebKit blocks. It contains the text, a list of runs, and a
list of lines. buildLines() breaks runs into lines according to the
available block width. It uses space-based break positions. Inner classes
Run, Fragment, and Line model the source runs and the resulting wrapped
lines.

### WebKitBlock

Concrete WebKit block. The constructor obtains a GeomEntry from WebKitGeom
and fills the source coordinates. rescale(float) scales left, right, and
top, while enforcing a minimum block width. getStyle() returns the computed
CSS style for the underlying element.

### WebKitBlocksCollector

DOM walker for the WebKit implementation. It extends
BlocksCollector<Node, WebKitBlock>. It classifies DOM nodes into markup
nodes, text nodes, and block nodes. The classification decides whether a
node contributes text to the current block, is traversed transparently, or
starts a new block.

### WebKitGeom

Executes injection.js in the WebEngine and builds a mapping from DOM nodes
to GeomEntry objects. It parses the returned JavaScript object slot by slot
and reads left, top, width, height, and text.

### GeomEntry

Immutable container for the source geometry of one DOM node. It stores x,
y, width, height, and text.

### BlocksCollector

Abstract DOM walker. Its process(node) method implements the traversal
logic: text nodes are appended to the current block, markup nodes are
traversed without creating a block, and other nodes create a block, walk
their children, and then keep the block if saveBlock() returns true.

### BlockGeom

Vertical layout engine. It sorts blocks by top and then by left, builds a
matrix of vertical distances between horizontally overlapping blocks, and
moves lower blocks down. The nested Block class stores left, right, top,
and height, and implements Comparable.

### Chromite

Alternative driver over Chrome DevTools Protocol. It connects to
localhost:9222, creates a tab and a DevTools session, and provides
navigate(url), getHtml(), and getPage(). getPage() executes page.js and
deserializes the result with Gson into Elements.

### Elements

Gson model for a collection of page elements. It exposes the children as an
array.

### Element

Gson model for one page element. It stores tagName, x, y, width, height,
and children, and provides safe getters with default values.

## Current Behavior

### WebKit collection

WebKitBlocks.process(desiredWidth) throws IllegalArgumentException when
desiredWidth is not positive. It then clears the old blocks, collects new
blocks from the body, computes the maximum right edge, calculates the scale
as desiredWidth divided by maxWidth, rescales all blocks, builds lines, and
runs BlockGeom. On any Throwable it returns an empty list.

The mutation observer injection is installed once. After a successful page
load, the WebKitBlocks instance is exposed to JavaScript as webKitBlocks and
the mutation observer script is executed.

### Line building

WebKitBlockBase.buildLines() iterates over runs. For each run it calculates
break positions after spaces, then fills the available width with fragments.
When no space remains, it starts a new line. When a run is longer than the
available width and has no usable break, it splits the run at the width
boundary.

### Vertical layout

BlockGeom.process() sorts the blocks. For every pair of blocks it consults
the distance matrix. If the pair intersects horizontally, the lower block
is pushed below the upper block using the stored vertical distance.

## Known Issues and Required Work

This section lists the deficiencies that must be addressed.

### 1. Incorrect intersection width in BlockGeom.buildMatrix()

The method calls:

intersects(b1.left, b1.right - b1.left, b2.left, b2.right - b1.left)

The fourth argument is expected to be the width of the second block, but it
is currently b2.right - b1.left. It must be b2.right - b2.left. The current
expression makes the horizontal intersection test incorrect and can produce
wrong vertical layout decisions.

### 2. Lines clearing depends on the number of runs in WebKitBlockBase.buildLines()

The loop begins with:

for (var r : runs)
    this.lines.clear();

This clears the lines once per run. If runs is empty, lines is never
cleared. The intent is clearly to clear lines once before the loop, not
inside it. This must be changed to a single clear before iterating over
runs.

### 3. Inconsistent height calculation in WebKitBlockBase

getBottom() returns top + lines.size(), while getHeight() returns
lines.size(). Both should be based on the dedicated height field. The
reliance on lines.size() makes the behavior fragile if lines and height
ever diverge. The methods should consistently use the height field.

### 4. Broad exception swallowing

BlocksCollector.process() and WebKitBlocks.process() catch Throwable and
log only getMessage(). This hides stack traces and may produce unhelpful
output when getMessage() is null. The code should catch more specific
exceptions, log the full stack trace, and avoid silently returning an empty
list when the real problem should be visible to the caller.

### 5. Missing resource protection in Chromite.readResource()

readResource(String) calls getClass().getResourceAsStream(resName) and then
passes the result to InputStreamReader without checking for null. If page.js
is missing, getResourceAsStream() returns null and a NullPointerException is
thrown instead of a clear error. The method must check for null and report
the missing resource explicitly.

### 6. Missing JavaScript resource files

The files injection.js, mutation_observer_injection.js, and page.js are used
by WebKitGeom, WebKitBlocks, and Chromite, but they are not present among
the listed project files. If they are not available elsewhere in the build
classpath, the corresponding runtime code will fail. Their location and
packaging must be verified.

### 7. Fragile slot iteration in WebKitGeom.Scanner

The loop condition is:

!(o = root.getSlot(i)).getClass().equals(String.class)

This assumes that the JavaScript result always ends with a String sentinel
and that no slot is null. A null slot causes a NullPointerException, and a
missing sentinel causes an infinite or invalid loop. The iteration must be
made robust, with a documented termination condition and explicit null
handling.

### 8. Mutation observer listener installed only when the injection is null

WebKitBlocks.enableMutationObserver() adds the load listener only when the
cached mutationObserverInjection is null. This means the listener is set up
once per static injection and may not be reattached if the engine changes or
if the setup needs to be repeated. The intended lifecycle should be
documented and made explicit.

### 9. Parallel stream used for a cheap sequential mutation

WebKitBlocks.process() uses:

blocks.parallelStream().forEach(b -> b.rescale(scale));

The rescale operation is trivial and performs no blocking work. Parallel
execution provides no meaningful benefit and introduces nondeterministic
ordering only in the side effects. It should be a sequential forEach.

### 10. Duplicated and unclear node classification in WebKitBlocksCollector

The isMarkupNode() method contains commented-out markers and two separate
switch statements over the same tag name. The classification is hard to
follow and error prone. It should be rewritten as a single clear switch
with explicit handling for each relevant tag.

### 11. Unused imports and dead code

Several files contain unused imports. Chromite.java is a notable example.
WebKitBlockBase also contains a debug stop() method that throws a
RuntimeException and is not used in production. These items should be
removed.

### 12. Gson models rely on reflection for private fields

Elements and Element expose only getters and have private fields with no
setters or constructors. Deserialization may work through Gson reflection,
but the model is implicit and brittle. The classes should provide explicit
constructors or setters, or the fields should be made directly accessible in
a documented way.

## Acceptance Criteria

1. BlockGeom.buildMatrix() uses the correct second block width.
2. WebKitBlockBase.buildLines() clears lines exactly once and works for an
   empty run list.
3. Height-related methods use the height field consistently.
4. Exceptions are handled without swallowing the full diagnostic
   information.
5. Chromite.readResource() reports a missing resource clearly.
6. All required JavaScript resources are packaged and loadable.
7. WebKitGeom.Scanner terminates correctly even for null slots.
8. The mutation observer lifecycle is explicit and reliable.
9. Rescaling is performed sequentially.
10. Node classification in WebKitBlocksCollector is readable and
    maintainable.
11. Dead code and unused imports are removed.
12. The Gson models have explicit, maintainable serialization support.

