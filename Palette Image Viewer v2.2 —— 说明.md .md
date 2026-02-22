# Palette Image Viewer  
## 架构设计与实现原理说明

注：此文档为ChatGPT所编写。

---

## 一、项目概述

Palette Image Viewer 是一个面向 **4bpp 索引图像（Indexed Image）与 16 色调色板（Palette）** 的专业级查看与编辑工具，主要用于经典游戏资源（如 *Metal Slug* 系列）的逆向分析、修改与再创作。

项目的核心目标包括：

- 准确解析并显示 **BIN 格式的 4bpp 像素数据**
- 正确支持 **BGR555（Little Endian）调色板**
- 提供接近 **Photoshop 操作逻辑** 的编辑体验
- 保证 **所有编辑操作可撤销 / 重做**
- 使“显示结果”与“源数据”始终一一对应

在 2.x 版本中，项目经历了一次完整的架构级重构，从早期的单体 Swing 程序，演进为**模块清晰、职责明确、可长期维护的编辑系统**。

---

## 二、整体架构思想

### 1. 架构总览

项目整体采用以下混合架构模式：

- **MVC（Model–View–Controller）**
- **Command Pattern（Undo / Redo）**
- **Service Layer（复杂逻辑解耦）**

整体数据与控制流如下：

```
UI（Swing）
 ↓ 事件
 AppController
 ↓
 Model / Service
 ↓
 Command（Undo）
```

核心原则：

- **UI 不直接修改数据**
- **所有可逆操作必须封装为 Command**
- **Controller 是唯一的“操作入口”**

---

## 三、文件结构说明

```text
src/
├─ app/
│  ├─ PaletteImageViewer.java
│  ├─ AppController.java
│  └─ AppState.java
│
├─ model/
│  ├─ ProjectModel.java
│  ├─ IndexedImageModel.java
│  ├─ PaletteModel.java
│  └─ OverlayImageModel.java
│
├─ ui/
│  ├─ PixelCanvas.java
│  ├─ LineNumberGutter.java
│  ├─ PaletteColumnBar.java
│  └─ PaletteHexEditor.java
│
├─ service/
│  ├─ FileService.java
│  ├─ QuantizeService.java
│  └─ OverlayTransformService.java
│
├─ undo/
│  ├─ Command.java
│  ├─ History.java
│  ├─ CompositeCommand.java
│  ├─ PixelStrokeCommand.java
│  ├─ PaletteEditCommand.java
│  └─ OverlayApplyCommand.java
│
└─ util/
   ├─ HexUtil.java
   ├─ HexDump.java
   ├─ ColorQuantizer.java
   ├─ PaletteCodec.java
   └─ ImageUtil.java
```

## 四、核心模块原理说明

### 1. AppState —— 全局编辑状态

`AppState` 用于保存**当前编辑上下文**，包括：

- 当前工具（画笔 / 橡皮 / 变换）
- 缩放比例（Zoom）
- 画笔大小
- 当前选中调色板索引
- 是否显示 Overlay 原图
- 是否将索引 0 显示为透明

它的特点是：

- **不存储实际数据**
- 只描述“当前用户处于什么状态”

------

### 2. ProjectModel —— 项目数据聚合

`ProjectModel` 是一个纯数据层聚合对象，包含：

- `IndexedImageModel`：主图像
- `PaletteModel`：调色板
- `OverlayImageModel`：外部导入图片

它的作用是：

- 作为 Controller 与 UI 之间的数据桥梁
- 提供统一的 `changed()` 回调，用于刷新界面

------

### 3. IndexedImageModel —— 4bpp 图像模型

该模型负责：

- 保存 **原始 BIN 像素数据**
- 每个 byte 表示 **两个像素（高 / 低 nibble）**
- 根据设置的宽度计算高度
- 提供：
  - `getIndexAt(x, y)`
  - `setIndexAt(x, y, idx)`
  - byte offset ↔ 像素坐标转换

**所有图像编辑行为最终都体现在这个模型中**。

------

### 4. PaletteModel —— 调色板模型

PaletteModel 管理调色板的 **原始 16-bit 数据**，其特点包括：

- 使用 **BGR555（Little Endian）**
- 支持 **任意 byte offset 作为起始位置**
- 每次展示 16 个颜色（32 byte）

功能点：

- raw16 ↔ RGB 转换（通过 PaletteCodec）
- 修改调色板颜色（支持 Undo）
- 保存回原始调色板文件

------

### 5. OverlayImageModel —— 外部图片 Overlay

OverlayImageModel 用于临时存放外部导入图片：

- 原始 ARGB 像素
- 量化后的调色板索引
- 当前缩放比例
- 位移
- 镜像状态

Overlay 的特点是：

- **不直接修改主图**
- 只有在“应用 Overlay”时才会写入 IndexedImageModel
- 整个应用过程是一个 Undo 单位

------

## 五、UI 层关键实现原理

### 1. PixelCanvas —— 核心画布

PixelCanvas 是整个项目中逻辑密度最高的 UI 组件，负责：

- 只渲染 **当前可见区域**（性能关键）
- 支持：
  - 画笔
  - 橡皮
  - 取色（Option）
- 将一次拖动行为收集为 **一笔（CompositeCommand）**
- 显示 Overlay（原图 / 量化图）
- Overlay 的拖动、缩放、镜像

PixelCanvas 永远不直接修改 Model，而是通过 Controller 生成 Command。

------

### 2. LineNumberGutter —— 行号与 Offset

该组件与 PixelCanvas 同步滚动，用于显示：

- 当前显示行对应的 **byte offset**
- 与右侧 Hex Dump 精确对齐

------

### 3. PaletteColumnBar —— 调色板列显示

调色板以 **16 列竖排**方式显示，支持：

- 左键点击选中画笔颜色
- 右键弹出颜色编辑窗口
- 拖拽调色板文件直接加载

------

### 4. PaletteHexEditor —— 调色板源数据编辑

用于直接编辑调色板的 **16-bit Hex 值**：

- 支持手动输入（如 `1042`）
- 自动同步 RGB 显示
- 修改行为进入 Undo 系统

------

## 六、Undo / Redo 机制原理

### 1. Command 接口

所有可撤销操作必须实现：

```
void undo();
void redo();
String name();
```

### 2. History 栈

History 维护两个栈：

- undoStack
- redoStack

行为规则：

- 新命令 push → redoStack 清空
- undo → pop undoStack → 执行 undo → push redoStack
- redo → pop redoStack → 执行 redo → push undoStack

------

### 3. 一笔（CompositeCommand）

画笔拖动时：

- 每个像素变化是一个 delta
- 一次鼠标按下 → 一个 CompositeCommand
- 确保撤销逻辑符合用户直觉

------

## 七、Overlay 与量化原理

外部图片导入流程：

1. 读取外部图片（ARGB）
2. QuantizeService：
   - 使用 ColorQuantizer
   - 计算与调色板每个颜色的距离
3. 得到最近索引或 fallback
4. 保存到 OverlayImageModel
5. 显示在画布中
6. 应用 Overlay → OverlayApplyCommand

------

## 八、保存与未保存提示机制

项目内部维护“脏状态”：

- 任意 Command 执行 → 标记为未保存
- 保存成功 → 清除脏状态
- 关闭窗口 / 打开新文件 → 弹出确认提示

------

## 九、设计总结

Palette Image Viewer 并非一个“简单查看器”，而是一个：

- 数据与显示严格分离
- 所有编辑行为可回滚
- 支持复杂工作流（Overlay + Palette + Image）
- 可持续演进的 **像素编辑系统内核**

该架构已为后续功能预留充分空间，包括但不限于：

- 动画帧支持
- 多调色板切换
- 批量处理
- 脚本化导出