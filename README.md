# Shelf

An Apple TV-style home screen for Google TV and Android TV, built for the Chromecast with Google TV. No ads, no recommendations and no account. Written in Kotlin with Jetpack Compose for TV. Website: https://shelf-tv.github.io

![Shelf on a Chromecast with Google TV](https://shelf-tv.github.io/img/home.jpg)

Shelf collects nothing. It only goes online to check GitHub for updates (see the [privacy note](PRIVACY.md)).

## Features

- **Top Shelf:** the focused app's name in large type, over a soft colour wash taken from its own artwork.
- **Favourites first:** the top row holds the apps you use most, and every other app sits in a grid below. Moving down slides the Top Shelf away, like tvOS.
- **Tiles:** they lift and catch a sheen when focused, and show the app's name.
- **Hold OK on an app** to open it, move it (it wiggles and you drag it with the D-pad), hide it, see App Info or uninstall it.
- **Back or Home** always jumps to the top.
- **Updates itself:** when there's a new version, a pop-up offers it.
- **Light on slow sticks:** each app's backdrop is drawn once, so nothing redraws while the screen is still.

## Installing on a TV

Shelf isn't on the Play Store, so you install it with the free **Downloader** app.

1. On the TV, install **Downloader** (by AFTVnews) from the Play Store.
2. Let it install apps: *Settings → Apps → Security & restrictions → Unknown sources → Downloader*.
3. Open Downloader and enter the code `8063834`, then choose **Download Shelf** on the page that opens. Or enter `shelf-tv.github.io/get` to download straight away. That address always gives the newest version.
4. Choose **Install**.

### Making Shelf the Home screen

Google TV keeps its own home screen in charge of the Home button, so there are two ways to put Shelf there.

- **On the TV, no computer needed:** go to *Settings → System → Accessibility → Shelf Home Button* and turn it on. Pressing Home, or anything else that opens the Google TV home screen, now brings you to Shelf.
- **With a computer (more reliable):** this swaps the home screen properly and you can undo it. You need `adb` and *Wireless debugging* turned on in the TV's developer options.

  ```sh
  git clone https://github.com/shelf-tv/Shelf-TV && cd Shelf-TV
  ./scripts/install.sh <tv-ip>:<port>     # downloads the latest Shelf from GitHub and makes it Home
  ./scripts/restore.sh <tv-ip>:<port>     # puts the Google TV home screen back
  ```

  Add `--no-home` to install without changing the home screen, or `--local` to install your own build. If the TV has a Shelf signed with a different key (one you built yourself), the script offers to uninstall it first.

The Home button has to come from a remote paired with the streaming device itself. If your TV's own remote controls it over HDMI, the TV keeps the Home button for its own menus and no app can change that.

## Updating

Shelf updates itself. A pop-up on the home screen offers new versions, and you choose **Update now**. The first time, Android asks you to allow Shelf to install updates, and after that it's one click. If you choose **Later**, a blue dot on the Settings tile reminds you. Your app order and hidden apps are kept.

Shelf 1.0.0 doesn't have the updater, so update it once with the Downloader code or address, and from then on it's automatic.

## Building

You need JDK 17 and the Android SDK (`platforms;android-35`).

```sh
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk
```

Judge smoothness on release builds, because debug Compose builds stutter on a Chromecast.

Your own builds are signed with the debug key, so they can't install over a published release (which uses the release key). Uninstall the release first.

## Releasing

Bump `versionCode` and `versionName` in `app/build.gradle.kts`, add the version to [CHANGELOG.md](CHANGELOG.md), commit, then run `./scripts/release.sh`. It builds and signs the APK, tags the version and publishes a GitHub Release with `shelf.apk` attached. The website's `/get` address and the Downloader code pick it up straight away, and every Shelf on a TV offers it within a few hours.

The website lives in its own repo: [shelf-tv/shelf-tv.github.io](https://github.com/shelf-tv/shelf-tv.github.io).
