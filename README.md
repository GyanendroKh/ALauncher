<p align="center">
  <img src="app/src/main/ic_launcher-playstore.png" alt="A Launcher icon" width="128">
</p>

<h1 align="center">A Launcher</h1>

<p align="center">
  A minimal Android launcher inspired by the Z Launcher. Draw letters on the home screen to find
  apps, contacts and more, recognized on the device by a small neural network.
</p>

## Features

- **Draw to search**: draw letters or digits anywhere on the home screen to find apps. A
  horizontal line deletes a letter, a line to the right adds a space, and unclear scribbles are
  ignored.
- **Search by purpose**: find apps by what they are for, not only by their name.
- **Contacts and the web**: call or text contacts, or search the web for the drawn letters.
- **Smart home screen**: the apps you use most at this time of day and day of the week.
- **Dock**: drag apps to the dock, or add them from the app menu.
- **App drawer**: swipe from the edge to open an alphabetical list of every app, with a fast
  scroller along the side.
- **App menu**: app shortcuts, app info, store page, hide and uninstall.
- **Glanceable**: the time and date open the clock and calendar, with the next calendar event
  below the date.
- **Weather**: the clock turns into the sun, or into the moon in its current phase, with clouds,
  rain, snow, fog or lightning around it.
- **Notification badges**: the number of notifications on the icons of apps.
- **Hidden apps**: keep apps off the home screen and out of the list of apps.
- **Black, white and gray**: a quiet theme that leaves room for the wallpaper.

Contacts, calendar, weather and notifications are off until you turn them on in the settings, and only
then is the permission asked for. The internet is only used for the weather: while it is turned on,
your location, rounded to about 10 km, is sent to [Open-Meteo](https://open-meteo.com), which provides
the weather data under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Building

Needs JDK 17 or newer and the Android SDK. The app supports Android 7.0 (API 24) and newer.

```sh
./gradlew assembleDebug             # Builds app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug              # Installs it on a connected device
./gradlew testDebugUnitTest         # Runs the unit tests
./gradlew connectedDebugAndroidTest # Runs the UI tests on a connected device
```

Then press the home button and choose A Launcher, or use **Set as default launcher** in its
settings.

## Project structure

| Directory                  | What it has                                                                  |
| -------------------------- | ---------------------------------------------------------------------------- |
| [`app`](app)               | The launcher, in Kotlin with Jetpack Compose and Material 3                   |
| [`hwr`](hwr)               | Training the handwriting recognition model with PyTorch, see its [README](hwr/README.md) |
| [`litert`](litert)         | Building the LiteRT interpreter that runs the model, with only the ops it uses |

### Handwriting recognition

The letters are recognized on the device by a small convolutional network, trained on
[EMNIST](https://www.nist.gov/itl/products-and-services/emnist-dataset),
MNIST,
[UJI Pen Characters 2](https://archive.ics.uci.edu/dataset/177/uji+pen+characters+version+2) and
doodles from [Quick, Draw!](https://github.com/googlecreativelab/quickdraw-dataset) to tell
characters apart from everything else. The model is at
[`app/src/main/assets/letters.tflite`](app/src/main/assets/letters.tflite), and runs with
[LiteRT](https://github.com/google-ai-edge/LiteRT) built from source with only the ops that it
needs, to keep the app small:

```sh
cd hwr && uv run train.py && uv run convert_to_tflite.py   # Trains and replaces the model
docker build -f litert/Dockerfile --output app/src/main/jniLibs .   # Rebuilds the native library
```

See [`hwr/README.md`](hwr/README.md) for more, and for the licenses of the datasets.

## License

[MIT](LICENSE). The datasets used to train the model have their own licenses, see
[`hwr/README.md`](hwr/README.md).
