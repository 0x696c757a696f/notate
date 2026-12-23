# Getting started

## Install

1. On the tablet, open the [latest release](https://github.com/0x696c757a696f/notate/releases/latest).
2. Download the file ending in `-arm64-v8a.apk` and open it. Android asks once for permission to install from the browser or file manager.
3. The `.sha256` file beside it is only a checksum for people who want to verify the download.

Requirements: Android 8.0 or later on a 64-bit ARM device.

## Updating from the old Notate

Notate has the same application id as the app it replaced, so the new version installs over the old one.

- The first time it starts it shows **Moving your notes to the new format** with a counter. Notebooks, folders and books kept inside the old app are copied into the new library. Project folders you had picked on shared storage are scanned too.
- The old files are not changed or deleted.
- Anything that could not be read is listed at the end under **Show details**.
- You can run it again for another folder from **Settings, Import, Import from old Notate**.

What does not come over: the old app's settings, and cloud sync (Google Drive, WebDAV), which this version does not have. Use **Backup** to a folder instead.

## Coming from the Notate Next test app

The test app (`com.alexdremov.notate.next`) keeps its own data. In that app open **Settings, Backup, Back up now**, then in Notate open **Settings, Backup, Restore from backup…** and choose the same folder. After checking your notes you can uninstall the test app.

## First notebook

Tap **+** on the bookshelf, pick a paper template and a page size, and write. The **+** menu also imports PDFs, EPUB and HTML files, HTML folders, Markdown handouts and `.notate` files.
