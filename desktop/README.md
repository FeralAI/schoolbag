# Schoolbag in a window

The same pages as the Android app on a Linux handheld's second screen, beside the game in Proton: an ordinary Java
window over a whole X screen. Only the live readings (a long press on the time line) aren't there. Tested on ArmadaOS.

The pages come from code it shares with the app: `core/`, `HudPresenter`, `Poller`, `App`, and the painter the checks
use (`../app/dev/DesktopPainter.java`). Only this is the desktop's:

- `src/Main.java`: the start and the settings.
- `src/Window.java`: the window, the timers, and the finished page on the screen.
- `src/X11Touches.java`: the touchscreen, with every finger.
- `src/android/`: the two Android classes that `Poller` and `App` use.

## Build and install

`./build.sh` needs a JDK, 25 or newer, and writes `out/schoolbag.jar` and `out/isaac.sh`. Put both in a folder with:

- `art/`: the art bundle (see `../tools/artbundle`). It holds game art, so it is never committed or shared.
- `java/`: a Java 25 runtime for the device, unless it has one.

The Desktop workflow on GitHub builds the same two files for every change, and starts the window once. Files downloaded
from there need `chmod +x isaac.sh`.

The folder has to be writable: `settings.properties` and `schoolbag.log`, the place to look when something is wrong, go
there.

The game needs the Schoolbag mod, and this as its Steam launch option (it adds `--luadebug` by itself):

    /path/to/isaac.sh %command%

The window fills one X display, so the second screen has to be a display of its own (as with one gamescope per screen).
The page is as wide as the screen, up to 16:9; on a taller shape there is black above and below. If the display isn't
found by itself, only the game starts. Then name it in the launch option, for example display `:2`:

    SCHOOLBAG_DISPLAY=:2 /path/to/isaac.sh %command%

Under gamescope, touches need its touch mode 4 (`--default-touch-mode 4`).
