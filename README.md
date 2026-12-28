# Meet Manager 1.0

A free desktop app for managing swim meets. It creates a meet folder with a `.swim` file and a formatted Excel event spreadsheet.

## Features

- **Meet setup**: create a meet with name, pool length, lanes, date, and save location.
- **Light/dark mode**: theme switch (remembered between launches).
- **Generated files**: `<Meet Name>.swim` and `<Meet Name>.xlsx` in the meet folder.
- **Excel import** (separate screens):
  - Event Sheet import for event definitions.
  - AthleteEvent import for swimmer entries and seed times (`NT` when missing).
- **Athlete-event sheet**: generates `<Meet Name>-AthleteEvents.xlsx` for event selections and seed times.

## Upcoming Features

See [What's next](What's%20Next.md).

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
