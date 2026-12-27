[English](README.md) | [Русский](README.ru.md) | [中文](README.zh-CN.md)

# LUWRAIN 浏览器

LUWRAIN 浏览器是 LUWRAIN 平台上一个面向盲人无障碍的网页浏览器。它使用 JavaFX WebEngine 渲染网页，通过 `org.luwrain.web` 包将加载的页面转换为矩形文本块，并通过 `BlockArea` 将这些块呈现给用户。

提议的结构面向智能代理的集成。这些代理将通过 LUWRAIN 通用智能工具添加。这样可以在已加载的页面上打开聊天，并向语言模型下达关于如何处理页面元素的指令。

该项目由两个紧密相关的部分组成：

- 来自 `org.luwrain.web` 的网页块实现。
- 来自 `org.luwrain.app.browser` 的浏览器应用。

网页块层的主要目的是将网页转换为一组具有坐标、换行和垂直布局的矩形文本块。浏览器应用消费这些块，并将其作为无障碍区域呈现给盲人。

## 主要特性

- 基于 JavaFX WebEngine 和 DOM 遍历的 WebKit 渲染。
- 将加载的页面转换为带坐标的矩形文本块。
- 避免视觉重叠的换行和垂直块布局。
- 基于 Chrome DevTools Protocol 的替代 Chromite 驱动。
- 通过 `browser` 和 `chromite` 命令注册 LUWRAIN 扩展。
- URL 输入和表单文本编辑对话框。
- 页面信息视图。
- 显示底层 WebView 的图形模式。
- 支持 `AreaAiOperations`，因此可以通过 LUWRAIN AI 聊天助手控制页面。

## 需求与依赖

## 架构与数据流

WebKit 流程是主要路径：

1. `WebKitBlocks.process(desiredWidth)` 开始收集。
2. `WebKitBlocksCollector` 遍历 DOM 并生成 `WebKitBlock` 对象。
3. 每个 `WebKitBlock` 从 `WebKitGeom` 获取其源几何信息。
4. 所有块都被缩放至所需宽度。
5. 每个块通过 `WebKitBlockBase.buildLines()` 构建其行。
6. `BlockGeom` 垂直排列这些块。

浏览器应用按如下方式消费 WebKit 流程：

1. `App` 创建 `WebView` 并获取其 `WebEngine`。
2. 页面加载成功后，`App` 运行 `new WebKitBlocks(webEngine).process(100)`。
3. 生成的块被过滤并转换为 `WebBlock` 对象。
4. `WebBlock` 对象被分配给 `MainLayout` 中的 `BlockArea`。

Chromite 流程是替代驱动：

1. Chromite 通过 CDP 连接到正在运行的 Chrome 实例。
2. `Chromite.getPage()` 执行 `page.js`。
3. 结果通过 Gson 反序列化为 `Elements` 和 `Element`。

## 已知问题与待完成工作

当前代码包含一些已知问题，应在后续工作中解决：

- `BlockGeom.buildMatrix()` 在水平相交测试中对第二个块使用了错误的宽度。
- `WebKitBlockBase.buildLines()` 每次运行只清空一次行，而不是在循环前清空一次。
- `WebKitBlockBase` 中与高度相关的方法依赖 `lines.size()`，而不是专用的高度字段。
- `BlocksCollector.process()` 和 `WebKitBlocks.process()` 捕获 `Throwable`，可能隐藏完整的诊断信息。
- `Chromite.readResource()` 不检查缺失的资源流。
- JavaScript 资源 `injection.js`、`mutation_observer_injection.js` 和 `page.js` 必须经过验证并正确打包。
- `WebKitGeom.Scanner` 的槽位迭代脆弱，需要显式的 null 处理。
- mutation observer 监听器的生命周期不明确且不可靠。
- `WebKitBlocks.process()` 对廉价的顺序变更使用了并行流。
- `WebKitBlocksCollector` 中的节点分类重复且不清晰。
- 多个文件包含未使用的导入和死代码。
- `Elements` 和 `Element` 依赖 Gson 对私有字段的隐式反射。
- 多个面向用户的字符串硬编码为俄语。
- 多个字段被存储但未使用：`Conv.sett`、`WebBlock.srcBlock` 和 `WebLine.srcLine`。
- 一些文件包含被注释掉的代码和格式不一致的问题。

## 验收标准

网页块实现必须满足以下标准：

1. `BlockGeom.buildMatrix()` 使用正确的第二个块宽度。
2. `WebKitBlockBase.buildLines()` 恰好清空行一次，并适用于空的运行列表。
3. 与高度相关的方法一致地使用高度字段。
4. 异常处理时不吞掉完整的诊断信息。
5. `Chromite.readResource()` 清晰地报告缺失的资源。
6. 所有必需的 JavaScript 资源都已打包且可加载。
7. `WebKitGeom.Scanner` 即使在槽位为 null 时也能正确终止。
8. mutation observer 的生命周期明确且可靠。
9. 缩放按顺序执行。
10. `WebKitBlocksCollector` 中的节点分类可读且易于维护。
11. 死代码和未使用的导入被移除。
12. Gson 模型具有明确且易于维护的序列化支持。

