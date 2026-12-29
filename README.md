# Meet Manager 1.0

A free desktop app for managing swim meets, from event setup and athlete registration through heat sheets, results entry, and results sheets.

## Features

- **Meet setup**: create and open meets with pool length, lanes, date, and save location.
- **Meet files**: works with the meet's `.swim` file and formatted Excel workbooks.
- **Excel import** (separate screens):
  - Event Sheet import for event definitions.
  - AthleteEvent import for swimmers, event selections, and seed times (`NT` when missing).
- **Direct editing**: add, edit, and delete events and athlete names/entries inside the app; changes update the `.swim` file and spreadsheets.
- **Spreadsheet editor**: open the Event and AthleteEvent `.xlsx` files in-app, with checkboxes for relay and participation flags.
- **Athlete-event sheet**: generates `<Meet Name>-AthleteEvents.xlsx` for event selections and seed times.
- **Heat sheet PDF**: generates `<Meet Name>-HeatSheet.pdf` with seeded heats, lane assignments, and relay support.
- **Results entry workspace**: enter finals times and DQs, auto-calculates places, supports multiple heats, and saves results automatically.
- **Results sheet PDF**: generates `<Meet Name>-ResultsSheet.pdf` sorted by place, with seed and finals times and `--` for DQs.
- **Time handling**: normalizes entered times (for example, `1.23.45` to `1:23.45`).
- **Light/dark mode**: theme switch (remembered between launches).

See [What's next](What's%20Next.md) for planned work.

# Getting Started

## Standard Installation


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

To run it, open `build\win\Free Meet Manager\Free Meet Manager.exe` (keep the `app\` and `runtime\` folders next to it). Optionally, move those folders to ```%USERPROFILE%\AppData\Local\Programs```, or use InnoSetup (install it by double clicking on the ```.url``` file and downloading from the official website) and the ```.iss``` file provided to create a ```setup.exe``` file.


## License

MIT License — see [LICENSE](LICENSE).
