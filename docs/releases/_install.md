
---

## Which file to download · 下载哪个文件

| File · 文件 | What it is · 是什么 |
|---|---|
| `@FILE@` | The app. Download this one. · 应用本体，下载这个。 |
| `@FILE@.sha256` | Checksum, only for verifying the download. · 校验值，只在想核对下载是否完整时用。 |
| Source code (zip, tar.gz) | Added by GitHub; not needed to install. · GitHub 自动附带的源码，安装用不到。 |

**Install · 安装**

1. Download the `.apk` on the tablet and open it. · 在平板上下载 `.apk` 并打开。
2. Allow the install when Android asks. A newer Penvulo updates the one you have and keeps your notes; it does not replace Notate. · 按提示允许安装。新版会更新已装的 Penvulo 并保留笔记；它不会替换 Notate。
3. If Android says the app is not installed or the signatures differ, the copy on the tablet was signed with another key (for example a CI debug build). Back up in Settings, uninstall, install this file, restore. · 如果提示“未安装”或签名不一致，说明平板上的那份是用别的密钥签的（例如 CI 调试版）。先在 Settings 里备份，卸载，安装本文件，再恢复。

Needs Android 8.0+ on a 64-bit ARM device (arm64-v8a). Low-latency ink needs an Onyx Boox tablet. · 需要 Android 8.0 及以上的 64 位 ARM 设备（arm64-v8a）。低延迟书写需要文石 Boox 平板。

Version `@NAME@` (code `@CODE@`), signed with the **@KEY@** key. · 版本 `@NAME@`（代号 `@CODE@`），使用 **@KEY@** 密钥签名。
