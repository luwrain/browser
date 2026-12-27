# Browser Application Package Specification

## Purpose

This package implements the LUWRAIN browser application. It provides a
graphical web view based on JavaFX WebEngine, converts loaded pages into
rectangular text blocks from the `org.luwrain.web` package, and exposes
those blocks to the user through a `BlockArea`. The package also registers
the application with the LUWRAIN extension system and provides supporting
dialogs, resource strings, and layout classes.

The package is built around the web blocks implementation described in
`spec-web.md`. The application code is a consumer of `WebKitBlocks`,
`WebKitBlock`, and `WebKitBlockBase.Line`.

## Package Overview

The Java files in this directory belong to the package
`org.luwrain.app.browser`, except for `layouts/InfoLayout.java`, which
belongs to `org.luwrain.app.browser.layouts`.

Files:

- `Extension.java` - LUWRAIN extension registration.
- `Conv.java` - user dialogs for URL entry and form text editing.
- `Strings.java` - resource string declarations.
- `WebBlock.java` - adapter from `WebKitBlock` to `Block`.
- `WebLine.java` - adapter from `WebKitBlockBase.Line` to `BlockLine`.
- `App.java` - main application class.
- `MainLayout.java` - main application layout.
- `TestBlocks.java` - static test data for the block area.
- `layouts/InfoLayout.java` - page information layout.

## Extension.java

`Extension` is a final class extending `EmptyExtension`. It is registered
with the LUWRAIN extension loader through
`@AutoService(org.luwrain.core.Extension.class)`.

Behavior:

- `getCommands(Luwrain)` returns two `SimpleShortcutCommand` instances:
  `browser` and `chromite`.
- `getExtObjects(Luwrain)` returns two extension objects:
  - A `DefaultShortcut` named `chromite` targeting
    `org.luwrain.app.chromite.App`.
  - A `DefaultShortcut` named `browser` targeting
    `org.luwrain.app.browser.App`. This shortcut overrides `prepareApp`
    so that:
    - With no arguments, it creates one `org.luwrain.app.browser.App`.
    - With arguments, it creates one application per non-empty argument.
    - With only empty arguments, it falls back to one default application.
- `i18nExtension` adds the command title for `browser` in English
  (`Internet`) and Russian (`Интернет`).
- `getControlPanelFactories` returns a single `SettingsFactory` from
  `org.luwrain.settings.browser`.

## Conv.java

`Conv` is a package-private final helper class for dialogs that require user
input.

Fields:

- `Luwrain luwrain`
- `Settings sett`
- `Set<String> openUrlHistory`

Constructor:

- Accepts the owning `App`.
- Reads `luwrain` from the application.
- Initializes `openUrlHistory` as an empty `HashSet`.
- Sets `sett` to `null`; the assignment is marked `FIXME` and references a
  commented-out registry-based creation.

Methods:

- `String openUrl(String initialValue)` opens a URL input popup using
  `Popups.editWithHistory`. The popup title is `"Открытие страницы"` and the
  label is `"Адрес:"`. It returns null when the result is null or blank,
  otherwise returns the entered value.
- `String formTextEdit(String prevValue)` opens a text popup for form
  editing. It validates `prevValue` with `NullCheck.notNull` and returns the
  popup result. The popup title is `"Редактирования формы"` and the label is
  `"Текст в поле:"`.

Known issues:

- `sett` is always null and is not used.
- All user-facing strings are hardcoded in Russian.
- The file has inconsistent indentation and an extra closing brace.

## Strings.java

`Strings` is a public interface annotated with
`@ResourceStrings(langs = { "en", "ru" })`.

Declared methods:

- `String actionHistoryPrev()`
- `String actionOpenUrl()`
- `String actionRefresh()`
- `String actionShowGraphical()`
- `String actionStop()`
- `String appName()`
- `String loading()`
- `String settHomePage()`
- `String settRunJavaScript()`
- `String settSectionName()`
- `String settUserAgent()`

Known issues:

- Several declared strings are not used by the current application code:
  `actionHistoryPrev`, `actionRefresh`, `actionStop`, `loading`, and all
  `sett*` methods.

## WebBlock.java

`WebBlock` is a package-private final class implementing
`org.luwrain.controls.block.Block`.

Fields:

- `final int x`
- `final int y`
- `final int width`
- `final ArrayList<WebLine> lines`
- `final WebKitBlock srcBlock`

Constructors:

- `WebBlock(int x, int y, int width, List<WebLine> lines)` creates a block
  from explicit geometry and lines. It rejects negative `x`, `y`, and
  `width`. It copies the lines and sets `srcBlock` to null.
- `WebBlock(WebKitBlock srcBlock)` creates a block from a `WebKitBlock`. It
  validates `srcBlock`, reads `getLeft()`, `getTop()`, and `getWidth()`,
  and converts each source line to a `WebLine`. The source block is stored
  in `srcBlock`.

Implemented `Block` methods:

- `getWidth()` returns `width`.
- `getX()` returns `x`.
- `getY()` returns `y`.
- `getLineCount()` returns `lines.size()`.
- `getLine(int index)` returns `lines.get(index)`.

Known issues:

- `srcBlock` is stored but not used.
- The `List<WebLine>` argument in the first constructor is not validated
  for null and its elements are not validated.

## WebLine.java

`WebLine` is a package-private final class implementing
`org.luwrain.controls.block.BlockLine`.

Fields:

- `final String text`
- `final Line srcLine` where `Line` is `org.luwrain.web.WebKitBlockBase.Line`.

Constructors:

- `WebLine(String text)` validates the text and sets `srcLine` to null.
- `WebLine(Line srcLine)` validates the source line, copies its `text`, and
  stores the source line.

Known issues:

- `srcLine` is stored but not used.

## App.java

`App` is the main application class. It is final and extends
`AppBase<Strings>`.

Constants:

- `LOG_COMPONENT = "browser"`.
- `LOAD_INITIAL = true`.

Fields:

- `final String arg`
- `Conv conv`
- `MainLayout mainLayout`
- `WebEngine webEngine`
- `WebView webView`
- `Runnable firstSwitching`

Constructors:

- `App()` delegates to `App(null)`.
- `App(String arg)` calls `super(Strings.class)` and stores `arg`, using an
  empty string when `arg` is null.

Initialization:

- `onAppInit()` creates a `Conv`.
- Inside `FxThread.runSync`, it creates a `WebView` and obtains its
  `WebEngine`.
- Sets the WebEngine user data directory to
  `getLuwrain().getPath("var:luwrain.browser")`.
- Adds a listener on the load worker `stateProperty` that calls
  `onStateChanged`.
- A commented-out block shows intended handlers for progress, alert, prompt,
  confirm, error, and key release.
- Hides the `WebView` with `setVisible(false)`.
- Creates `MainLayout`.
- Sets the application name from `getStrings().appName()`.
- When `LOAD_INITIAL` is true, calls `showGraphical`:
  - Installs an `ESCAPE` key handler that plays `Sounds.OK` and closes the
    graphical mode.
  - Sets `firstSwitching` to close the graphical mode.
  - Makes the `WebView` visible.
  - Loads `https://luwrain.org`.
- Returns `mainLayout.getAreaLayout()`.

Lifecycle:

- `onEscape()` closes the application and returns true.

Load handling:

- `onStateChanged(ObservableValue, State, State)`:
  - Returns early when the new state is null.
  - Logs a debug message using `Log.debug(LOG_COMPONENT, ...)`.
  - On `SUCCEEDED`:
    - Runs `firstSwitching` if set and clears it.
    - Reads `webEngine.getTitle()`.
    - Creates `new WebKitBlocks(webEngine).process(100)`.
    - On the UI thread, filters blocks with `i.visible`, converts each to a
      `WebBlock`, assigns the result to `mainLayout.webArea`, updates the
      application name, and plays `Sounds.OK`.
  - On `FAILED`, plays `Sounds.ERROR` on the UI thread.

Accessors:

- `getConv()` returns the `Conv`.
- `getEngine()` returns the `WebEngine`.
- `getView()` returns the `WebView`.

Known issues:

- The call `Log .debug(LOG_COMPONENT, ...)` contains an unusual space and
  uses a logging helper rather than the log4j logger required by the core
  specification for core code. This is application code, but the helper
  usage is suspicious.
- `LOAD_INITIAL` is always true, so initial loading behavior is not
  configurable at runtime.
- The initial `showGraphical` call is made before the layout is returned.
- There is substantial commented-out code.
- The file has inconsistent indentation.

## MainLayout.java

`MainLayout` is a package-private final class extending `LayoutBase`.

Fields:

- `final App app`
- `final BlockArea webArea`

Constructor:

- Calls `super(app)`.
- Creates `BlockArea.Params` with the control context and an `Appearance`.
- Creates a `BlockArea` that overrides `onSystemEvent` to handle the
  `PROPERTIES` code for `SystemEvent.Type.REGULAR` by calling `onShowInfo`.
- Initially populates the area with `TestBlocks.getTestBlocks()`.
- Sets the area layout with two actions:
  - `open-url` on F6, calling `actOpenUrl`.
  - `show-graphical` on F10, calling `actShowGraphical`.

Methods:

- `actOpenUrl()` opens the URL popup with initial value `https://`, loads the
  entered URL in the FX thread, and returns true. It returns false when the
  popup is cancelled.
- `onShowInfo()` creates an `InfoLayout` with a closing callback that
  restores `MainLayout.this`, sets it as the application area layout, and
  announces the active area.
- `actShowGraphical()` shows the graphical mode. It installs an `ESCAPE`
  handler on the view that plays `Sounds.OK` and closes the graphical mode,
  makes the view visible, and returns it.
- Inner class `Appearance` implements `BlockArea.Appearance`:
  - `announceFirstBlockLine` and `announceBlockLine` cast the line to
    `WebLine` and set the event response to `text(webLine.text)`.
  - `getBlockLineTextAppearance` returns `webLine.text`.

Known issues:

- The file has inconsistent indentation.
- Actions for history navigation, refresh, and stop declared in `Strings`
  are not wired here.

## TestBlocks.java

`TestBlocks` is a package-private final class containing a single static
method.

Method:

- `static WebBlock[] getTestBlocks()` returns four hardcoded `WebBlock`
  instances with Russian text. The blocks are arranged as a simple two-column
  layout and are used as initial content before a real page is loaded.

Known issues:

- Test data is hardcoded in Russian and not loaded from resources.
- The blocks exist only as a temporary initial view.

## layouts/InfoLayout.java

`InfoLayout` is a public final class extending `LayoutBase` in the package
`org.luwrain.app.browser.layouts`.

Fields:

- `final App app`
- `final SimpleArea textArea`

Constructor:

- Accepts the owning `App` and an `ActionHandler closing`.
- Uses `FxThread.runSync` to read `app.getEngine().getTitle()` and
  `app.getEngine().getLocation()` into `AtomicReference` objects.
- Creates a `SimpleArea` with the control context, the title
  `"Информация о странице"`, and content lines:
  - an empty line,
  - the location,
  - the title,
  - an empty line.
- Sets the area layout to `textArea` and installs the closing handler.

Known issues:

- The area title is hardcoded in Russian.

## Cross-Cutting Observations

- The Java files in this directory are application-level code, not the web
  blocks implementation described in `spec-web.md`. The web blocks classes
  referenced by `App.java`, `WebBlock.java`, and `WebLine.java` are expected
  to be provided by the `org.luwrain.web` package and are not present among
  these files.
- Several user-facing strings are hardcoded in Russian even though `Strings`
  and `@ResourceStrings` are available.
- Several fields are stored but never used: `Conv.sett`, `WebBlock.srcBlock`,
  and `WebLine.srcLine`.
- Multiple files contain commented-out code and inconsistent formatting.
- `App.java` is the primary consumer of `WebKitBlocks.process(100)`. The
  blocks are filtered by a public `visible` field before being converted to
  `WebBlock` instances.

