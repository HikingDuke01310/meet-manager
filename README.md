# Meet Manager 1.0

A free desktop app for managing swim meets through a clear, simple-to-use interface. It creates a folder for each meet, saves the meet setup as a `.swim` file, and generates a formatted Excel event spreadsheet from a master template.

## Current Features

### Main window
- **New Meet** button opens the General Setup screen.
- **Open Meet File** button is present but not yet wired up.
- Modern interface with a **small light/dark switch**; the selected theme is remembered between launches
- Responsive layout: components move and scale proportionally when the window is resized (powered by `Resizer`), with a minimum window size of 1024×576 to keep controls from overlapping.
- Default window size 1280×720.
- If a window is fullscreen/maximized, the next window opens fullscreen too.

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
- **Illegal character handling**: characters that cannot be used in folder/file names (`\ / : * ? " < > |`) and spaces are replaced with underscores in the saved folder/file name.
- After setup, the app creates the meet files and opens the meet UI.

### Files created
- A new folder named after the sanitized meet name is created inside the chosen save folder.
- Inside that folder:
  - `<Meet Name>.swim` — a plain-text meet file. The first four lines store: meet name, pool length, number of lanes, and meet date. Imported event lines and swimmer lines follow, separated by a line of `=` characters when both are present.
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

### Meet UI / Excel import
- Separate **Import Event Sheet (.xlsx)** and **Import AthleteEvent Sheet (.xlsx)** buttons open dedicated import screens with instructions and file choosers, so the two file types are not mixed up. Each screen rejects the wrong type with a clear message.
- **Event sheet import** (the generated event sheet format: `Event #`, `Length`, `Stroke`, `Gender`, `Relay`, `# of participants (if relay)`, `Age Group`):
  - Saves event lines as:
    ```text
    Event#/Length/Stroke/Gender/Relay/#ppl/AgeGroup
    ```
  - Length uses `m` or `yd` based on the meet's pool length selection.
  - Non-relay events save `NA` for participants (uses `NA`, not `N/A`, because `/` is the `.swim` field separator).
- **Roster import** (a sheet with `Last Name` and `First Name` headers, plus event columns such as `Event 1`, `Event 2`, optional `Seed time` columns after each event, and optional `Relay Swimmer #`):
  - Saves swimmer lines with each event followed by its seed time:
    ```text
    Lastname/Firstname/Ev#/SeedTime/Ev#/SeedTime/(if relay)swimmer#/
    ```
  - Seed times default to `NT` when no seed time is available.
- Re-importing replaces the imported event/swimmer lines while keeping the four setup lines and the `=` section separator.
- **Athlete-event sheet generation**: after import, when event definitions and/or roster entries are available, the app generates `<Meet Name>-AthleteEvents.xlsx` in the meet folder (without editing the master template). It contains:
  - a `Team Name:` row at the top (enter once for the team)
  - `Last Name` and `First Name` columns
  - one column per event, named like `Event 2: Female 2-10 100m backstroke relay`, followed by a `Seed time` column
  - `TRUE`/`FALSE` values under each event for each athlete (pre-filled from roster entries when available)
  - 50 pre-filled data rows so the sheet is ready to edit

### Packaging and cross-platform support
- **macOS app bundle**: `./gradlew Mac` builds a self-contained `build/MacOS/Free Meet Manager.app` with a bundled Java runtime using `jpackage`, then zips it to `build/MacOS/Free Meet Manager-macOS.zip`.
- **Windows app image (no WiX required)**: `./gradlew.bat Win` (run on Windows) builds a portable app folder at `build/win/Free Meet Manager/` containing `Free Meet Manager.exe` plus the bundled `app/` and `runtime/` folders, then zips it to `build/win/Free Meet Manager-Windows.zip`.
- Distribute the whole Windows app folder (or the zip) — the `.exe` must stay next to `app/` and `runtime/`.
- Optional Windows installer: package the app-image folder with an external tool such as [Inno Setup](https://jrsoftware.org/isinfo.php) to create a `setup.exe`.
- Errors that occur inside the packaged app are shown as on-screen dialogs, since a packaged app may have no visible console.
- The `Mac` and `Win` tasks remove the previous app image first, so they can be rebuilt cleanly.

## Upcoming Features:

See [What's next](What's%20Next.md).

## Getting Started


## Standard Installation

<!-- Add installation instructions here -->

### macOS
- Download the ```.zip``` file
- Double click on the file to extract the ```.app``` file. Currently, this app is only available for Apple M-series (Apple Silicon) Macs.

### Windows
- Download the ```.exe``` file
- Double click on the file, to run the installer
  - The ```Install for me only``` option **doesn't require administrative privileges**, but needs to be installed for every account on that computer
  - The ```Install for everyone``` option installs the app for every user on that computer, but **requires administrative privileges**

### Building from source

#### Requirements
- **JDK 25 or newer** (developed and tested with JDK 27). `Main` uses an instance `main` method, which requires Java 25+.
- Gradle is not required separately — use the included Gradle wrapper (`./gradlew` / `gradlew.bat`).
- For packaging: `jpackage` must be available (included with modern JDKs).

#### Run from source
```zsh
./gradlew run
```

#### Build and run the macOS app
```zsh
./gradlew Mac
open "build/MacOS/Free Meet Manager.app"
```
The zipped app is also created at `build/MacOS/Free Meet Manager-macOS.zip`.

#### Build a Windows portable app (on Windows)
```powershell
.\gradlew.bat Win
```
This creates:
- `build\win\Free Meet Manager\` (portable app folder)
- `build\win\Free Meet Manager-Windows.zip` (zip for distribution)

To run it, open `build\win\Free Meet Manager\Free Meet Manager.exe` (keep the `app\` and `runtime\` folders next to it).

#### Build a distributable folder
```zsh
./gradlew installDist
```



### Project Structure

| Path | Purpose |
|---|---|
| `src/main/java/Main.java` | Entry point, main window, spreadsheet generation, path/template resolution, dialogs |
| `src/main/java/NewMeetGUI.java` | General Setup screen, input validation, meet folder and `.swim` writer |
| `src/main/java/UI.java` | Meet UI, Excel import, `.swim` event/swimmer writing, athlete-event sheet generation |
| `src/main/java/Resizer.java` | Proportional window/component resizing helper |
| `src/main/java/WorkbookCopier.java` | Reads the master workbook into a blueprint and rebuilds it with new values |
| `src/main/java/OpenMeetGUI.java` | Placeholder for opening existing meet files |
| `src/main/resources/MasterEventSheet.xlsx` | Master template bundled into the jar/app |
| `src/MasterEventSheet.xlsx` | On-disk master template used when running from source |
| `build.gradle` | Dependencies, run/package tasks (`Mac`, `Win`) |
| `What's Next.md` | Roadmap and planning notes for future builds |

## License

MIT License — see [LICENSE](LICENSE).
