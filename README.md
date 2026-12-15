# Psychiatry Reference for Android

A native, offline-first clinical reference prototype. Import a criteria Markdown file to use it for search and reading. A small demo catalog is available before import.

## Project layout

| Module | Responsibility |
| --- | --- |
| `app` | Android entry point, four primary destinations, chapter browser, reader, settings and local preferences |
| `core:design` | Compose themes, squircle geometry and raised or recessed surfaces |
| `core:reference` | Platform-independent entry model, sample catalog and ranked search |

The reference module has no Android dependency. Keep source review and verified content import separate from screen code. A future content source can populate the catalog without changing the reader's navigation.

## Build

Use Android Studio with JDK 17 and Android SDK platform 35. From the repository root run:

```powershell
.\gradlew.bat :core:reference:test :app:assembleDebug :app:lintDebug
```

On macOS or Linux, use `./gradlew`. Android Studio can also run the `app` configuration on a phone or emulator. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions runs the search tests, debug build and Android lint on pushes and pull requests. Its debug APK is available as a workflow artifact after a successful run.

## Try the prototype

- Search for `OCD`, `bipolar 2` or `DEMO-07`. The Codes filter matches fictional identifiers.
- Open a chapter and bookmark an entry. Check Saved and Recent, then reopen an entry with airplane mode enabled.
- Open Bipolar II Disorder, follow its related episode, and use Android Back.
- Try the light and dark themes and larger Android font settings.

## Clinical content

The demo screens use placeholder criteria and fictional identifiers. Incorporating verified DSM-5-TR material requires appropriate content rights, a versioned source with traceable revisions and clinical review before release.

Visual reference: [AKAspanion ui-neumorphism](https://akaspanion.github.io/ui-neumorphism/).

## Import local Markdown

In the app, use **Import criteria Markdown** on Search or **Settings → Sources**. Select the UTF-8 Markdown file from Android Files. After indexing, the imported catalog becomes the source for Search, Browse, bookmarks and recent entries. The app keeps a private copy for offline use. Replacing the file requires a successful import and leaves the previous catalog available if indexing fails.

The importer recognizes an explicit Markdown heading such as `### Diagnostic Criteria` or `### Diagnostic Criteria F80.82` nested under a disorder heading. It indexes each section until the next heading of equal or higher rank and preserves the criteria body and its original list markers. It does not infer hierarchy lost in Markdown conversion. The entry source view shows the original heading line. Clinical material is imported on-device and is separate from the Git repository.

## Build with a private reference

For a personal build with the reference ready on first launch, place the authorized UTF-8 Markdown file at `private-content/criteria-source.md` before assembling the APK. Gradle packages this directory as assets. The app uses the bundled source by default and a successfully imported local replacement takes precedence. The private directory is ignored by Git, and the resulting APK contains the source and should be handled accordingly.

## Offline ICD-11 tab

The optional private asset `private-content/icd11-mms-2018.json` is generated from the supplied WHO ICD-11 MMS 2018 PDF. With PyMuPDF installed, run the following from the project directory.

```powershell
python tools/index_icd11.py "path/to/ICD-11.pdf" private-content/icd11-mms-2018.json
```

The extractor is designed for the supplied edition and layout. It indexes chapters 06, 07, and 17 and records both the chapter's printed page and the PDF page. The output and the source PDF stay outside Git.
