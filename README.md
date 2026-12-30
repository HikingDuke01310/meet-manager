# Meet Manager 1.0

A free desktop app for managing swim meets, from event setup and athlete registration through heat sheets, results entry, and results sheets.

## Features

- **Meet setup**: create and open meets with pool length, lanes, date, and save location.
<img width="1392" height="832" alt="1" src="https://github.com/user-attachments/assets/ab598ed0-85f3-47cb-a006-1d0d87b15918" />
<img width="1392" height="832" alt="6" src="https://github.com/user-attachments/assets/a89aad44-6aee-4d1f-bbaa-b8de11839b64" />

- **Meet files**: works with the meet's `.swim` file and formatted Excel workbooks.
- **Excel import** (separate screens):
  - Event Sheet import for event definitions.
  - AthleteEvent import for swimmers, event selections, and seed times (`NT` when missing).
- **Direct editing**: add, edit, and delete events and athlete names/entries inside the app; changes update the `.swim` file and spreadsheets.

<img width="1274" height="720" alt="8" src="https://github.com/user-attachments/assets/9b3af313-08ed-4f1e-b2d1-89414ee720f4" />
<img width="1274" height="720" alt="11" src="https://github.com/user-attachments/assets/a26fbbeb-fa4e-4c08-b7a7-5387c47aa339" />
<img width="1274" height="720" alt="12" src="https://github.com/user-attachments/assets/02d7be2a-39da-4b8b-a4f2-206667255e41" />



- **Spreadsheet editor**: open the Event and AthleteEvent `.xlsx` files in-app, with checkboxes for relay and participation flags.
- **Athlete-event sheet**: generates `<Meet Name>-AthleteEvents.xlsx` for event selections and seed times.
- **Heat sheet PDF**: generates `<Meet Name>-HeatSheet.pdf` with seeded heats, lane assignments, and relay support.
  <img width="972" height="630" alt="18" src="https://github.com/user-attachments/assets/9de77450-818c-48f7-acdc-a1a89b12bf44" />

- **Results entry workspace**: enter finals times and DQs, auto-calculates places, supports multiple heats, and saves results automatically.
  <img width="1274" height="720" alt="16" src="https://github.com/user-attachments/assets/eac28d5b-8d20-4807-a00e-918b8b2eface" />

- **Results sheet PDF**: generates `<Meet Name>-ResultsSheet.pdf` sorted by place, with seed and finals times and `--` for DQs.
  <img width="972" height="630" alt="20" src="https://github.com/user-attachments/assets/87346114-153b-4089-9c40-ca8320437bc1" />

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

To run it, open `build\win\Free Meet Manager\Free Meet Manager.exe` (keep the `app\` and `runtime\` folders next to it). Optionally, move those folders to ```%USERPROFILE%\AppData\Local\Programs```, or use InnoSetup (install it by double clicking on the ```.url``` file and downloading from the official website) and the ```.iss``` file. **NOTE: Please update the path in the ```.iss``` by scrolling to ```[Files]``` and replacing ```PATH\TO\``` to the real path.**

#### Build Linux packages (on Linux)
```bash
./gradlew Linux          # portable app image in build/linux/app/
./gradlew LinuxDeb       # .deb in build/linux/deb/
./gradlew LinuxRpm       # .rpm in build/linux/rpm/
./gradlew LinuxSnap      # .snap in build/linux/snap/
./gradlew LinuxFlatpak   # .flatpak in build/linux/flatpak/
./gradlew LinuxAll       # all of the above packages
```
These tasks must run on Linux because `jpackage` cannot cross-build Linux packages from macOS or Windows. They fail immediately with a clear message on other operating systems. The jpackage `jlink` step passes `--ignore-modified-runtime`, which keeps Fedora's modified OpenJDK `conf/security/java.security` from failing the build.

On Fedora:

```bash
sudo dnf install rpm-build desktop-file-utils dpkg fakeroot flatpak flatpak-builder
sudo snap install snapcraft --classic
flatpak remote-add --if-not-exists --user flathub https://flathub.org/repo/flathub.flatpakrepo
flatpak install --user -y flathub org.freedesktop.Platform//25.08 org.freedesktop.Sdk//25.08 org.freedesktop.Sdk.Extension.openjdk25//25.08
```

On Debian/Ubuntu:

```bash
sudo apt-get install fakeroot desktop-file-utils rpm flatpak flatpak-builder
sudo snap install snapcraft --classic
sudo flatpak remote-add --if-not-exists flathub https://flathub.org/repo/flathub.flatpakrepo
sudo flatpak install -y flathub org.freedesktop.Platform//25.08 org.freedesktop.Sdk//25.08 org.freedesktop.Sdk.Extension.openjdk25//25.08
```

Use `-PsnapDestructive=true` to build the Snap directly on the host instead of using snapcraft's container provider.

The Flatpak build uses the checked-in `manifest.json`, which clones the GitHub `main` branch and builds the app inside the Flatpak sandbox with the OpenJDK 25 SDK extension. Push your changes before running `./gradlew LinuxFlatpak` so the Flatpak includes them. You can also build it directly:

```bash
flatpak-builder --force-clean --disable-rofiles-fuse --repo=repo build-dir manifest.json
```

## License

MIT License — see [LICENSE](LICENSE).
