# Getting started

## Install

1. On the tablet, open the [latest release](https://github.com/0x696c757a696f/notate/releases/latest).
2. Download the file ending in `-arm64-v8a.apk` and open it. Android asks once for permission to install from the browser or file manager.
3. The `.sha256` file beside it is only a checksum for people who want to verify the download.

Requirements: Android 8.0 or later on a 64-bit ARM device.

## Coming from Notate

Penvulo is a separate app with its own id (`app.penvulo`). It installs beside Notate, and Android does not let one app read another app's private storage, so nothing is moved by itself.

- **Notes in a folder you chose** (a Notate project created with "A folder I choose"): open **Settings, Import, Import from Notate…**, pick that folder, tick what you want and import. The originals are not changed.
- **Notes kept inside the Notate app** cannot be read from Penvulo. They stay in Notate, which keeps working next to Penvulo.
- Books and web pages: import the original PDF, EPUB or HTML files again from the **+** menu.
- Anything that could not be read is listed at the end under **Show details**.

What does not come over: Notate's settings, and cloud sync (Google Drive, WebDAV), which Penvulo does not have. Use **Backup** to a folder instead.

## Coming from the Notate Next test app

The test app (`com.alexdremov.notate.next`) is the same code under an earlier name. In that app open **Settings, Backup, Back up now**, then in Penvulo open **Settings, Backup, Restore from backup…** and choose the same folder. After checking your notes you can uninstall the test app.

## First notebook

Tap **+** on the bookshelf, pick a paper template and a page size, and write. The **+** menu also imports PDFs, EPUB and HTML files, HTML folders, Markdown handouts and `.notate` files.
