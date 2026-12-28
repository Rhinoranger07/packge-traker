# Package Tracker

## Set up (Ubuntu 24.04, once)
    sudo apt install openjdk-17-jdk zip unzip curl
Download the "Command line tools" zip from https://developer.android.com/studio and unzip it so that
`~/Android/cmdline-tools/latest/bin/sdkmanager` exists. Then:

    export ANDROID_HOME=~/Android
    $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;android-35" "build-tools;35.0.0"

## Key
Already have `release.jks`? Copy it into this folder. Set `KEY_ALIAS` if its alias is not `release`.
Only for a brand-new app that has never been installed:

    keytool -genkeypair -keystore release.jks -alias release -keyalg RSA -keysize 2048 -validity 10000

Keep two copies of release.jks and its password somewhere safe. Without them the app cannot be updated.

## Build
    ./build.sh

The APK is written to `build/`. For each new release raise `VERSION_CODE` in `version.properties`.
`build.sh` fetches ZXing 3.4.1 from Maven Central the first time. `./test.sh` runs the logic tests only.

## Database
Version 4, in `packages.db`. There are no upgrade steps from older versions yet: the app refuses to open
an older database and leaves it untouched. Add the steps in `Db.onUpgrade`.

## Going online later
Records carry a UUID, `updated_at` and a `deleted` flag. A server will still need rules for two phones
adding the same barcode, and for clock differences.
