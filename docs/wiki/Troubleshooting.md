# Troubleshooting

| Problem | What to try |
|---|---|
| The APK will not install over the old app | The signing key differs. Release builds and CI debug builds use different keys: install the same kind you had, or back up, uninstall, install, restore. |
| Notes from Notate are not here | Penvulo is a separate app. **Settings, Import, Import from Notate…** reads a project folder you chose in Notate; notes kept inside the Notate app stay there. See [Getting started](Getting-started.md). |
| Notes from Notate Next are missing | That app keeps separate data. Back up there, restore here. See [Getting started](Getting-started.md). |
| The pen lags on a web page | Use Write mode; try **Settings, Advanced, Pen surface on web pages**. Heavy pages with animations cost more: **Reduce motion** in the page options helps. |
| A web page stopped moving | It was frozen to save battery. Touch it. |
| Fingers stop scrolling while I write | Palm rejection is ignoring a large contact near the pen. Lift the palm, or set **Finger on page** to off and scroll with two fingers. |
| Ghost images on screen | Three-finger tap can be set to **Refresh**; **Full refresh every** does it automatically. |
| The app crashed | On the next start it offers the crash report once. Reports stay on the device unless you share them. |

To report a bug, open an [issue](https://github.com/0x696c757a696f/notate/issues) with the device model, the version from **Settings, About**, and the steps.
