# S3 Delver

S3 Delver is an Android app for browsing and managing S3 buckets. It works with AWS S3 and with any S3-compatible server: MinIO, Garage, Ceph, SeaweedFS, rclone, Cloudflare R2, Scaleway, and so on. You point it at an endpoint, give it credentials, and you can then use your buckets like folders on your phone.

It is written in Kotlin with Jetpack Compose and Material 3 Expressive, and only targets phones.

> [!NOTE]
> **This project is AI-assisted.** Most of the code, and this README, was written by an AI coding agent (Anthropic's Claude), working under the direction and review of a human maintainer. Every feature was tested on an emulator against real S3-compatible servers, but you should still read the code before trusting it with data you care about.

<table>
  <tr>
    <td><img src="contrib/screenshots/buckets.png" alt="Bucket list" width="240"></td>
    <td><img src="contrib/screenshots/browser.png" alt="Browsing a bucket" width="240"></td>
    <td><img src="contrib/screenshots/details.png" alt="Object details" width="240"></td>
  </tr>
  <tr>
    <td><img src="contrib/screenshots/share-link.png" alt="Presigned link with QR code" width="240"></td>
    <td><img src="contrib/screenshots/search.png" alt="Recursive search" width="240"></td>
    <td><img src="contrib/screenshots/selection.png" alt="Multi-selection" width="240"></td>
  </tr>
  <tr>
    <td><img src="contrib/screenshots/move.png" alt="Moving files with the folder picker" width="240"></td>
    <td><img src="contrib/screenshots/transfers.png" alt="Background transfers" width="240"></td>
    <td><img src="contrib/screenshots/editor.png" alt="Bucket configuration" width="240"></td>
  </tr>
</table>

The screenshots use made-up data served by a local test server.

## Features

### Buckets

- Configure as many buckets as you want, each with its own endpoint, region, credentials, path-style toggle and optional root prefix.
- List the buckets your credentials can see with **Discover**, and check the settings with **Test connection** before saving. Errors are spelled out: wrong keys, unknown bucket, unreachable host, TLS problems.
- Several buckets can share one configuration. They show up as separate entries, grouped under a section named after the configuration, and you edit them all from a single form.
- Buckets can be made read-only, so that nothing in them is uploaded, moved or deleted by accident.
- Secret keys are encrypted with a key held in the Android Keystore, and the database is excluded from cloud backups and device transfers.

### Browsing

- Folders first, with thumbnails or type icons, sizes and dates. Sort by name, size or last modified.
- Breadcrumbs, system back goes up one folder, pull to refresh, paginated listings for large folders.
- Filter the current folder, or search every subfolder recursively. The recursive search shows its progress and can be stopped.
- See the metadata of a file: size, content type, ETag, storage class, encryption, user metadata. Tap any value to copy it.
- View images, text, code and PDF documents without leaving the app. Swipe between the images of a folder, pinch or double tap to zoom.
- Choose what tapping a file does: show its details, view it, or open it with another app.
- Hidden files (names starting with a dot) can be shown or hidden.

### Managing files

- Select several items with a long press, then download, copy, move or delete them in one go. Rename works on a single item.
- Moving uses a small folder browser, where you can also create the destination folder.
- Copy to another folder or another bucket. Buckets sharing a connection are copied by the server itself. Between two different servers, files go through the phone as background transfers, keeping their content type and metadata.
- Folders are handled recursively. Copies larger than 5 GB use multipart copy.
- Create empty folders.

### Transfers

- Upload files from the system file picker, upload a whole folder with its structure, or share files to S3 Delver from any other app and choose a bucket and folder.
- Uploads never replace an existing file silently: you choose to replace it, keep both or skip it, for one file or for all of them.
- Download a single file anywhere through the system save dialog, or a whole selection into a folder of your choice.
- **Open with** fetches a file and hands it to another app.
- Transfers run in the background with a progress notification. Large uploads are split into multipart uploads, and a cancelled upload is aborted on the server.
- The transfers screen lists what is running and what is done, and lets you cancel or retry.

### Presigned URLs

- Generate a download link for any file, or an upload link that lets someone else put a file into the current folder.
- Expiry from 15 minutes up to the 7-day S3 limit, with a custom duration option.
- Copy the link, share it, or show it as a QR code.

### Settings

- Light, dark or system theme, dynamic color, and a pure black dark theme.
- Wi-Fi only transfers and the number of parallel transfers.
- Default expiry for presigned links.
- Thumbnails always, on Wi-Fi only or never, and up to a chosen file size, since each image has to be downloaded once to make its thumbnail.
- App lock with your fingerprint, face or screen lock, right after leaving the app or after a delay. It protects what is on screen; running transfers go on and still show their notifications.

## Requirements

- Android 12 (API 31) or newer.
- An S3 or S3-compatible endpoint. Plain HTTP endpoints and user-installed CA certificates are accepted, so self-hosted servers on a home network work out of the box.

## Building

The toolchain (Android SDK, Gradle, JDK 21) is pinned in `mise.toml`.

```sh
mise install
./gradlew assembleDebug
```

To build a release APK, sign it with your debug key and install it on a connected device:

```sh
ANDROID_SERIAL=<device> mise run install-release
```

Run the checks with:

```sh
./gradlew lint testDebugUnitTest
```

## Under the hood

- Kotlin, Jetpack Compose, Material 3 Expressive, Navigation 3
- MVVM with `StateFlow`, Hilt for dependency injection
- AWS SDK for Kotlin with the OkHttp engine
- Room for bucket configurations and transfer history
- WorkManager foreground workers for uploads, downloads and copies between servers
- Storage Access Framework for reading and writing files, without storage permissions
- ZXing for QR codes
- Coil for images
