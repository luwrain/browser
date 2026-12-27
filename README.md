[English](README.md) | [Русский](README.ru.md) | [中文](README.zh-CN.md)

# LUWRAIN Browser

LUWRAIN Browser is an accessible to the blind web browser application for the LUWRAIN
platform. It renders web pages with the JavaFX WebEngine, converts the
loaded page into rectangular text blocks through the `org.luwrain.web`
package, and exposes those blocks to the user through a `BlockArea`.

The proposed structure is oriented toward integration of intelligent agents.
Those agents will be added through the common LUWRAIN intelligent tools. This
makes it possible to open a chat on the loaded page and give instructions to
the language model about what to do with the page elements.

The project consists of two closely related parts:

- The web blocks implementation from `org.luwrain.web`.
- The browser application from `org.luwrain.app.browser`.

The main purpose of the web blocks layer is to turn a web page into a set of
rectangular text blocks with coordinates, wrapping, and vertical layout. The
browser application consumes those blocks and presents them as an accessible
area to the blind.

## Key Features

- WebKit rendering based on JavaFX WebEngine and DOM traversal.
- Conversion of loaded pages into rectangular text blocks with coordinates.
- Line wrapping and vertical block layout that avoids visual overlap.
- Alternative Chromite driver based on the Chrome DevTools Protocol.
- LUWRAIN extension registration with the `browser` and `chromite` commands.
- URL input and form text editing dialogs.
- Page information view.
- Graphical mode that shows the underlying WebView.
- Support for `AreaAiOperations`, so the page can be controlled through the
  LUWRAIN AI chat assistant.

## Architecture and Data Flow

The WebKit flow is the primary path:

1. `WebKitBlocks.process(desiredWidth)` starts collection.
2. `WebKitBlocksCollector` walks the DOM and produces `WebKitBlock` objects.
3. Each `WebKitBlock` gets its source geometry from `WebKitGeom`.
4. All blocks are rescaled to the desired width.
5. Each block builds its lines with `WebKitBlockBase.buildLines()`.
6. `BlockGeom` arranges the blocks vertically.

The browser application consumes the WebKit flow as follows:

1. `App` creates a `WebView` and obtains its `WebEngine`.
2. On successful page load, `App` runs `new WebKitBlocks(webEngine).process(100)`.
3. The resulting blocks are filtered and converted to `WebBlock` objects.
4. The `WebBlock` objects are assigned to the `BlockArea` in `MainLayout`.

The Chromite flow is an alternative driver:

1. Chromite connects to a running Chrome instance over CDP.
2. `Chromite.getPage()` executes `page.js`.
3. The result is deserialized with Gson into `Elements` and `Element`.

## Known Issues and Required Work

The current code contains known issues that should be addressed in future
work:

- `BlockGeom.buildMatrix()` uses an incorrect width for the second block in
  the horizontal intersection test.
- `WebKitBlockBase.buildLines()` clears lines once per run instead of once
  before the loop.
- `WebKitBlockBase` height-related methods rely on `lines.size()` instead of
  the dedicated height field.
- `BlocksCollector.process()` and `WebKitBlocks.process()` catch `Throwable`
  and may hide the full diagnostic information.
- `Chromite.readResource()` does not check for a missing resource stream.
- The JavaScript resources `injection.js`, `mutation_observer_injection.js`,
  and `page.js` must be verified and packaged correctly.
- `WebKitGeom.Scanner` has fragile slot iteration and needs explicit null
  handling.
- The mutation observer listener lifecycle is not explicit and reliable.
- `WebKitBlocks.process()` uses a parallel stream for a cheap sequential
  mutation.
- `WebKitBlocksCollector` node classification is duplicated and unclear.
- Several files contain unused imports and dead code.
- `Elements` and `Element` rely on implicit Gson reflection for private
  fields.
- Several user-facing strings are hardcoded in Russian.
- Several fields are stored but unused: `Conv.sett`, `WebBlock.srcBlock`,
  and `WebLine.srcLine`.
- Some files contain commented-out code and inconsistent formatting.

## Acceptance Criteria

The following criteria must be met for the web blocks implementation:

1. `BlockGeom.buildMatrix()` uses the correct second block width.
2. `WebKitBlockBase.buildLines()` clears lines exactly once and works for an
   empty run list.
3. Height-related methods use the height field consistently.
4. Exceptions are handled without swallowing the full diagnostic
   information.
5. `Chromite.readResource()` reports a missing resource clearly.
6. All required JavaScript resources are packaged and loadable.
7. `WebKitGeom.Scanner` terminates correctly even for null slots.
8. The mutation observer lifecycle is explicit and reliable.
9. Rescaling is performed sequentially.
10. Node classification in `WebKitBlocksCollector` is readable and
    maintainable.
11. Dead code and unused imports are removed.
12. The Gson models have explicit, maintainable serialization support.

