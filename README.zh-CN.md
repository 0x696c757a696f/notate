<p align="center"><img src="icon.svg" width="96" alt=""></p>
<h1 align="center">Penvulo</h1>
<p align="center"><b>为文石 Boox 墨水屏平板做的手写笔记</b><br>
笔记本 · PDF 批注 · 可以直接写字的 EPUB 和 HTML · 带公式和测验的讲义</p>
<p align="center"><a href="README.md">English</a> · <b>简体中文</b> · <a href="docs/wiki/首页.md">Wiki</a> · <a href="https://github.com/0x696c757a696f/notate/releases/latest">下载</a></p>

<p align="center"><img src="docs/skins.png" width="92%" alt="Penvulo 的六套皮肤：Paper、Graphite、Sepia、Blueprint、Forest、Contrast"></p>

> 应用界面目前只有英文，下文的界面名称保留英文原文。

## 为什么用 Penvulo

- **写起来像笔。** 书写时由文石的墨水屏驱动直接出墨，抬笔后再换成保存的笔画，不闪屏。
- **写满一页也不慢。** 新笔画只叠加到已有画面上，没变的部分不会重画。
- **省电。** 书写时没有轮询定时器，网页不用时自动冻结，屏幕只刷新必须刷新的区域。
- **笔记只在你的设备上。** 所有数据存在本机。网页文档在沙箱里运行，默认不能联网。没有账号，没有统计。

## 能做什么

| | |
|---|---|
| **书写** | 圆珠笔、钢笔、针管笔、铅笔、虚线笔、点线笔、荧光笔（自由或直线），八档粗细预设 |
| **擦除** | 整笔、局部、套索三种橡皮，涂抹擦除，只擦荧光笔，清空整页 |
| **图形** | 画完停住自动变规整，或直接选图形；填充、直尺、量角器、网格吸附 |
| **学习** | 遮挡胶带盖住答案，点一下揭开；用 Markdown 导入带公式和自动判分测验的讲义 |
| **阅读** | PDF 批注和目录，EPUB 3 与离线 HTML 上直接手写，页内查找 |
| **整理** | 文件夹、标签、标签页、分屏、页面缩略图、纸张模板、插入空白 |
| **保存** | 备份与恢复，`.notate` 文件包，导出 PDF 和 PNG |
| **外观** | 六套皮肤，两种工具栏尺寸，可选择工具栏显示哪些工具 |

## 安装

1. 在平板上打开[最新发布](https://github.com/0x696c757a696f/notate/releases/latest)，下载 `.apk` 文件。
2. 打开文件并允许安装。Penvulo 是独立的应用（`app.penvulo`），会和 Notate 并存，不会动 Notate 的数据。
3. 之前用 Notate 或 Notate Next 测试版？怎么把笔记带过来见[开始使用](docs/wiki/开始使用.md)。

要求：Android 8.0 及以上，64 位 ARM 设备。低延迟书写需要文石 Boox 平板；其他设备上笔走普通触摸通道。

## 构建

```bash
./gradlew -p next/core test            # 纯 JVM 核心，任何机器都能跑
./gradlew :next:app:assembleDebug      # 需要 Android SDK；只构建 arm64-v8a
```

| 路径 | 内容 |
|---|---|
| `next/core/*` | 数据模型、几何、笔迹、输入、文档逻辑、存储。不依赖 Android，每个模块都有单元测试。 |
| `next/android/*` | 编辑器、网页、PDF、书架、平台层（文石）、应用。 |
| `docs/wiki/` | 使用指南和开发说明。 |
| `AGENTS.md` | 改代码要遵守的规则：性能、耗电、内存、无障碍、安全。 |

Penvulo 起步于 [alexdremov/notate](https://github.com/alexdremov/notate) 的 fork，之后在 `next/` 目录里完全重写；原版代码保留在 git 历史中。为了让已有文件还能打开，Kotlin 包名和 `.notate` 文件扩展名沿用旧名字。

## 许可

MIT，见 [LICENSE](LICENSE)。讲义里的公式排版使用 JLaTeXMath（GPL v2，带链接例外）。

## 致谢

- [alexdremov/notate](https://github.com/alexdremov/notate)：本应用的起点
- [Onyx Boox SDK](https://github.com/onyx-intl/OnyxAndroidDemo)：墨水屏手写接口
- [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)
- [xnotes-android](https://github.com/shardulvs/xnotes-android)：涂抹擦除、插入空白、遮挡胶带的思路来源
