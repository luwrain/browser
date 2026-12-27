# LUWRAIN Browser

LUWRAIN Browser is an accessible web browser application for the LUWRAIN
environment. It renders web pages with the JavaFX WebEngine, converts the
loaded page into rectangular text blocks through the `org.luwrain.web`
package, and exposes those blocks to the user through a `BlockArea`.

The project consists of two closely related parts:

- The web blocks implementation from `org.luwrain.web`.
- The browser application from `org.luwrain.app.browser`.

The main purpose of the web blocks layer is to turn a web page into a set of
rectangular text blocks with coordinates, wrapping, and vertical layout. The
browser application consumes those blocks and presents them as an accessible
area.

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

## Requirements and Dependencies

The project requires:

- Java.
- JavaFX with WebEngine.
- LUWRAIN core.
- Gson for JSON models and the Chromite driver.
- A running Chrome instance reachable at `localhost:9222` for the Chromite
  driver.

The JavaScript resources `injection.js`, `mutation_observer_injection.js`,
and `page.js` must be present on the runtime classpath.

## Build and Run

Build the project with the standard LUWRAIN build process.

After installation, the browser is available in LUWRAIN through the
`browser` command. The `chromite` command launches the alternative Chromite
application.

The `browser` shortcut supports the following argument forms:

- No arguments: one default browser application is created.
- One or more non-empty arguments: one application is created per argument.
- Only empty arguments: one default browser application is created.

The Chromite driver expects a Chrome instance to be available over the
Chrome DevTools Protocol at `localhost:9222`.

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

## Package Structure

The project contains the following packages:

- `org.luwrain.web` - web block collection and layout.
- `org.luwrain.web.chromite` - CDP driver and Gson models.
- `org.luwrain.app.browser` - the browser application.
- `org.luwrain.app.browser.layouts` - additional application layouts.

## Main Components

Web blocks layer:

- `WebKitBlocks` - entry point of the WebKit implementation.
- `WebKitBlockBase` - base block class with line building.
- `WebKitBlock` - concrete WebKit block.
- `WebKitBlocksCollector` - DOM walker.
- `WebKitGeom` - geometry collection from JavaScript injection.
- `GeomEntry` - immutable source geometry container.
- `BlocksCollector` - abstract DOM walker.
- `BlockGeom` - vertical layout engine.
- `Chromite` - Chrome DevTools Protocol driver.
- `Elements` - Gson model for a collection of page elements.
- `Element` - Gson model for one page element.

Browser application layer:

- `Extension` - LUWRAIN extension registration.
- `App` - main application class.
- `MainLayout` - main application layout.
- `Conv` - URL and form text dialogs.
- `WebBlock` - adapter from `WebKitBlock` to `Block`.
- `WebLine` - adapter from `WebKitBlockBase.Line` to `BlockLine`.
- `Strings` - resource string declarations.
- `TestBlocks` - static initial test data.
- `layouts/InfoLayout` - page information layout.

## Usage

- Launch the browser with the `browser` command.
- Open a URL with the `open-url` action, bound to F6 by default.
- Switch to graphical mode with the `show-graphical` action, bound to F10 by
  default.
- Press Escape in graphical mode to return to the text block view.
- Open the page information view with the `properties` system command.
- Use the configured AI chat assistant to interact with the page through
  `AreaAiOperations`.

## Configuration

The application uses the LUWRAIN configuration system. Configuration points
declared by the application include:

- Home page.
- User agent.
- Whether JavaScript is enabled.
- Browser section settings.

The current application code declares several of these strings but does not
yet wire all of them into runtime behavior.

## Threading Model

The project follows the LUWRAIN threading model:

- JavaFX operations run through `FxThread.runSync`.
- Visible area updates happen on the LUWRAIN UI thread.
- Slow web and model operations are kept off the main UI thread.
- Area access and mutation respect the core requirement that they run on the
  main core thread.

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

## Development Guidelines

When modifying this project, follow the LUWRAIN development rules:

- Place opening curly braces on a new line in Java code.
- Write Javadoc and all other code comments only in English.
- Use log4j for logging in core code.
- Do not use the removed deprecated `Luwrain.getProperty` and
  `Luwrain.getFileProperty` methods. Use `Luwrain.getPath` for well-known
  paths and `Luwrain.getString` for well-known strings.
- Respect the LUWRAIN threading model for all area access and mutation.
- Prefer resource strings over hardcoded user-facing text.

## License and Links

This project is part of LUWRAIN.

See the main LUWRAIN project documentation for more information about the
environment and its architecture.

