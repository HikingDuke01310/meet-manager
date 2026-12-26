# Meet Manager 1.0

A free desktop app for managing swim meets through a clear, simple-to-use interface. It creates a folder for each meet, saves the meet setup as a `.swim` file, and generates a formatted Excel event spreadsheet from a master template.

## Current Features

### Main window
- **New Meet** button opens the General Setup screen.
- **Open Meet File** button is present but not yet wired up.
- Responsive layout: components move and scale proportionally when the window is resized (powered by `Resizer`), with a minimum window size of 1024×576 to keep controls from overlapping.
- Default window size 1280×720.

### Meet setup (General Setup screen)
- **Meet name** text field.
- **Pool length** selector:
  - Short Course (25m)
  - Long Course (50m)
  - 25 yards
  - 50 yards
- **Number of lanes** dropdown: 4–10 lanes.
- **Meet date** entry in `DD/MM/YYYY` format.
- **Save folder** entry that accepts short paths using `~` (for example `~/Documents`), which is expanded to the current user's home folder.
- **Input validation** before anything is written. The app shows a clear dialog when:
  - the meet name is empty,
  - no pool length is selected,
  - the meet date is empty,
  - the save folder field is empty,
  - the save folder does not exist or is not writable,
  - a file or folder cannot be created.
- **Illegal character handling**: characters that cannot be used in folder/file names (`\ / : * ? " < > |`) and spaces are replaced with underscores. When this happens, the app tells the user:
  > Illegal characters were replaced with underscores.

  and shows the original meet name next to the sanitized folder/file name.
- **Success dialog** showing the created meet folder and the generated spreadsheet path.

### Files created
- A new folder named after the sanitized meet name is created inside the chosen save folder.
- Inside that folder:
  - `<Meet Name>.swim` — a plain-text meet file storing four lines: meet name, pool length, number of lanes, and meet date.
  - `<Meet Name>.xlsx` — the generated event spreadsheet.

### Excel event spreadsheet generator
- Rebuilds a workbook from the master template (`MasterEventSheet.xlsx`) using Apache POI, preserving:
  - cell styles, fonts, borders, fills, number formats, alignment, rotation, indentation, wrap and shrink settings,
  - row heights, column widths, hidden rows and hidden columns,
  - merged regions,
  - formulas, numeric/boolean/error values,
  - hidden and very-hidden worksheet visibility,
  - all sheets in the template.
- Fills in the meet details automatically:
  - `Sheet1!B1` = meet name
  - `Sheet1!B2` = meet date
- Forces formula recalculation when the workbook is opened in Excel.
- **Master template lookup order** (so the generator keeps working even if the on-disk master sheet is deleted, and when running as a packaged app):
  1. A file passed with the `-Dmeetmanager.template=/path/to/file.xlsx` system property.
  2. `MasterEventSheet.xlsx` in the current working directory.
  3. `src/MasterEventSheet.xlsx` (when running from source).
  4. The copy bundled inside the application jar (`src/main/resources/MasterEventSheet.xlsx`).
- **Output location fallback** when the chosen folder cannot be used:
  1. The folder the meet file was saved in.
  2. A writable `output/` folder in the working directory.
  3. `~/Documents/Free Meet Manager`.
  4. The user's home folder.

### Packaging and cross-platform support
- **macOS app bundle**: `./gradlew Mac` builds a self-contained `build/MacOS/Free Meet Manager.app` with a bundled Java runtime using `jpackage`. The master template is included inside the app jar.
- **Windows app**: `./gradlew Win` builds a Windows `.exe` using `jpackage` (run on Windows).
- Errors that occur inside the packaged app are shown as on-screen dialogs, since a `.app` launched from Finder has no console output.
- The `Mac` and `Win` tasks remove the previous app image first, so they can be rebuilt cleanly.

## Upcoming Features:

See [What's next](What's%20Next.md).

## Getting Started

### Requirements
- **JDK 25 or newer** (developed and tested with JDK 27). `Main` uses an instance `main` method, which requires Java 25+.
- Gradle is not required separately — use the included Gradle wrapper (`./gradlew`).
- For packaging: `jpackage` must be available (included with modern JDKs).
- LibreOffice Java libraries (`juh`, `jurt`, `ridl`, `unoil`) are loaded from `LIBREOFFICE_JAVA` if set, otherwise from `~/Applications/LibreOffice.app/Contents/Resources/java`.

### Run from source
```zsh
./gradlew run
```

### Build and run the macOS app
```zsh
./gradlew Mac
open "build/MacOS/Free Meet Manager.app"
```

### Build a distributable folder
```zsh
./gradlew installDist
```

### Build a Windows executable (on Windows)
```zsh
./gradlew Win
```

## Project Structure

| Path | Purpose |
|---|---|
| `src/main/java/Main.java` | Entry point, main window, spreadsheet generation, path/template resolution, dialogs |
| `src/main/java/NewMeetGUI.java` | General Setup screen, input validation, meet folder and `.swim` writer |
| `src/main/java/Resizer.java` | Proportional window/component resizing helper |
| `src/main/java/WorkbookCopier.java` | Reads the master workbook into a blueprint and rebuilds it with new values |
| `src/main/java/OpenMeetGUI.java` | Placeholder for opening existing meet files |
| `src/main/resources/MasterEventSheet.xlsx` | Master template bundled into the jar/app |
| `src/MasterEventSheet.xlsx` | On-disk master template used when running from source |
| `build.gradle` | Dependencies, run/package tasks (`Mac`, `Win`) |
| `What's Next.md` | Roadmap and planning notes for future builds |

## License

MIT License — see [LICENSE](LICENSE).
