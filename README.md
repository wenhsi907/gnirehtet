# Gnirehtet 2.5.4 · wenhsi907 fork

This independent fork of [Genymobile/gnirehtet](https://github.com/Genymobile/gnirehtet)
builds on upstream v2.5.1. Version 2.5.4 adds `--inherit-network` to both
launchers so the [Android network mode](https://github.com/Genymobile/gnirehtet/pull/615)
survives a USB reconnect that restarts the VPN. It retains the USB recovery
and APK lookup improvements from v2.5.3 and the
[macOS socket cleanup](https://github.com/Genymobile/gnirehtet/pull/616) from v2.5.2.

[Download this fork](https://github.com/wenhsi907/gnirehtet/releases/latest)

This project provides **reverse tethering** over `adb` for Android: it
allows devices to use the internet connection of the computer they are plugged
on. It does not require any _root_ access (neither on the device nor on the
computer). It works on _GNU/Linux_, _Windows_ and _Mac OS_.

Currently, it relays [TCP] and [UDP] over [IPv4] traffic, but it does not
support [IPv6] (yet?).

[TCP]: https://en.wikipedia.org/wiki/Transmission_Control_Protocol
[UDP]: https://fr.wikipedia.org/wiki/User_Datagram_Protocol
[IPv4]: https://en.wikipedia.org/wiki/IPv4
[IPv6]: https://en.wikipedia.org/wiki/IPv6

Upstream limits maintenance to major blockers. This fork publishes its own builds.


## Flavors

Two implementations of _Gnirehtet_ are available:
 - one in **Java**;
 - one in **Rust**.


### Which one to choose?

Use the **Rust** implementation. The native binary consumes less CPU and memory,
and does not require a _Java_ runtime environment.

The relay server of _Gnirehtet_ was initially only implemented in Java. As a
benefit, the same "binary" runs on every platform having _Java 8_ runtime
installed. It is still maintained to provide a working alternative in case of
problems with the Rust version.


## Requirements

The Android application requires at least API 21 (Android 5.0).

For the _Java_ version only, _Java 8_ (JRE) is required on your computer. On
Debian-based distros, install the package `openjdk-8-jre`.

### adb

You need a recent version of [adb] (where `adb reverse` is implemented, it
works with 1.0.36).

It is available in the [Android SDK platform tools][platform-tools].

On Debian-based distros, you can alternatively install the package
`android-tools-adb`.

On Windows, if you need `adb` only for this application, just download the
[platform-tools][platform-tools-windows] and extract the following files to the
_gnirehtet_ directory:
 - `adb.exe`
 - `AdbWinApi.dll`
 - `AdbWinUsbApi.dll`

Make sure you [enabled adb debugging][enable-adb] on your device(s).

[adb]: https://developer.android.com/studio/command-line/adb.html
[enable-adb]: https://developer.android.com/studio/command-line/adb.html#Enabling
[platform-tools]: https://developer.android.com/studio/releases/platform-tools.html
[platform-tools-windows]: https://dl.google.com/android/repository/platform-tools-latest-windows.zip


## Get the app

Download an archive from the [v2.5.4 release][latest]. Both include the same signed
Android client and require `adb` on your PATH.

- [macOS on Apple Silicon][mac] — native Rust relay, ad hoc signed, without Apple notarization.
- [Java 8+][java] — portable relay for Windows, Linux and macOS, including Intel Macs.
- [Android APK][apk] — for manual installation only. The phone still needs a desktop relay.
- [SHA-256 checksums][sums] — from the download directory, run
  `grep " <filename>$" SHA256SUMS.txt | shasum -a 256 -c -` with your archive name.

[latest]: https://github.com/wenhsi907/gnirehtet/releases/tag/v2.5.4
[mac]: https://github.com/wenhsi907/gnirehtet/releases/download/v2.5.4/gnirehtet-rust-macos-arm64-v2.5.4.zip
[java]: https://github.com/wenhsi907/gnirehtet/releases/download/v2.5.4/gnirehtet-java-v2.5.4.zip
[apk]: https://github.com/wenhsi907/gnirehtet/releases/download/v2.5.4/gnirehtet-v2.5.4.apk
[sums]: https://github.com/wenhsi907/gnirehtet/releases/download/v2.5.4/SHA256SUMS.txt

Extract the full archive. You can run the launcher from a different directory.
It looks for `gnirehtet.apk` beside the executable or JAR. Set `GNIREHTET_APK`
to override the path. If the correct client is installed, `start` skips this lookup.
Use the bundled client and relay together. The upstream Homebrew package targets a
different Android app.

The fork uses its own signing key and package ID `com.github.wenhsi907.gnirehtet`.
It can coexist with the upstream installation. Stop any active Gnirehtet
session before switching, since the clients share an ADB tunnel and only one
VPN can be active per Android user. First launch requires VPN approval.


## Run (simple)

_Note: On Windows, replace `./gnirehtet` by `gnirehtet` in the following
commands._

The application has no UI, and is intended to be controlled from the computer
only.

If you want to activate reverse tethering for exactly one device, just execute:

    ./gnirehtet run

While `run` is open, plugging the same device back in restores the tunnel
and starts the client with the same options. When several devices are attached,
use `./gnirehtet run SERIAL`. The monitor watches the local ADB server on port
5037. Press _Ctrl+C_ to stop the selected client and relay.

If the relay port is busy, `run` and `autorun` exit before changing any phone.
Use `./gnirehtet start` to connect to a known running relay or
`./gnirehtet run -p 31417` to use another port.

### Keep network metering across reconnects

On Android 10 or later, use `--inherit-network` to follow the phone's default
network. For example, apps waiting for unmetered access can continue using
an unmetered Wi-Fi connection after the VPN restarts. Metered connections
remain metered. The option is off by default.

    ./gnirehtet run --inherit-network --stop-on-disconnect

The two options work independently. Both launchers send the selected options
on every start, including USB reconnects and ADB server restarts. If you used
a manual `--ez inheritNetwork true` intent, add `--inherit-network` to the
launcher command as well. Stop the previous session before changing options.
The phone does not save these choices for future launcher sessions.

### Optional stop on disconnect

    ./gnirehtet run --stop-on-disconnect

The default keeps the Android VPN active and waiting during a tunnel outage.
With this option, the Android client releases the VPN after 12 seconds without
a relay connection, including initial connection failure. Reconnecting within
the grace period cancels the timer. Once the VPN stops, traffic can resume
over the phone's own Wi-Fi or mobile data, which may incur charges.

Both flags also work with `start`, `restart`, `autorun` and `autostart`.
Use `restart` to change the mode of a running client. For manual Android
intents, append `--ez stopOnDisconnect true` to the START command.
This is independent of `--ez inheritNetwork true`.


On Windows, for convenience, you can double-click on `gnirehtet-run.cmd`
instead (it just executes `gnirehtet run`, without requiring to open a
terminal).

The very first start should open a popup to request permission:

![request](assets/request.jpg)

A "key" logo appears in the status bar whenever _Gnirehtet_ is active:

![key](assets/key.png)

Alternatively, you can enable reverse tethering for all connected devices
(present and future) by calling:

    ./gnirehtet autorun


## Run

You can execute the actions separately (it may be useful if you want to reverse
tether several devices simultaneously).

Start the relay server and keep it open:

    ./gnirehtet relay

Install the `apk` on your Android device:

    ./gnirehtet install [serial]

In another terminal, for each client, execute:

    ./gnirehtet start [serial]

To stop a client:

    ./gnirehtet stop [serial]

To reset the tunnel (useful to get the connection back when a device is
unplugged and plugged back while gnirehtet is active):

    ./gnirehtet tunnel [serial]

The _serial_ parameter is required only if `adb devices` outputs more than one
device.

For advanced options, call `./gnirehtet` without arguments to get more details.


## Run manually

The `gnirehtet` program exposes a simple command-line interface that executes
lower-level commands. You can call them manually instead.

To start the relay server:

    ./gnirehtet relay

To install the apk:

    adb install -r gnirehtet.apk

To start a client:

    adb reverse localabstract:gnirehtet tcp:31416
    adb shell am start -a com.genymobile.gnirehtet.START \
        -n com.github.wenhsi907.gnirehtet/com.genymobile.gnirehtet.GnirehtetActivity

On Android 10 or later, if the device has a connected, unmetered default network
(e.g. Wi-Fi) but apps remain stuck waiting for downloads over Gnirehtet, you can
opt in to inheriting that network's capabilities instead of declaring the VPN as
its own underlying network:

    adb reverse localabstract:gnirehtet tcp:31416
    adb shell am start -a com.genymobile.gnirehtet.START \
        -n com.github.wenhsi907.gnirehtet/com.genymobile.gnirehtet.GnirehtetActivity \
        --ez inheritNetwork true

Stop an already running client before starting it with a different mode.
The default behavior is unchanged. This alternative may not be appropriate for
devices with no connected default network; some apps use legacy connectivity APIs.

To stop a client:

    adb shell am start -a com.genymobile.gnirehtet.STOP \
        -n com.github.wenhsi907.gnirehtet/com.genymobile.gnirehtet.GnirehtetActivity


## Environment variables

`ADB` defines a custom path to the `adb` executable:

```bash
ADB=/path/to/my/adb ./gnirehtet run
```

`GNIREHTET_APK` defines a custom path to `gnirehtet.apk`:

```bash
GNIREHTET_APK=/usr/share/gnirehtet/gnirehtet.apk ./gnirehtet run
```


## Why _gnirehtet_?

    rev <<< tethering

(in _Bash_)


## Developers

Read the [developers page].

To exercise both extracted release bundles on an isolated Unix test machine
with Java 8+, Python 3 and port 5037 free, run
`python3 tests/release_smoke.py /path/to/gnirehtet-rust-macos-arm64 /path/to/gnirehtet-java`.
The test uses a mock ADB executable and a loopback device monitor. It requires no phone.

Thanks to the contributors of upstream [#392](https://github.com/Genymobile/gnirehtet/pull/392),
[#399](https://github.com/Genymobile/gnirehtet/pull/399) and
[#594](https://github.com/Genymobile/gnirehtet/pull/594) for the related proposals.

[developers page]: DEVELOP.md


## Licence

    Copyright (C) 2017 Genymobile

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

        http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.


## Articles

- [Introducing “gnirehtet”, a reverse tethering tool for Android][medium-1] ([French version][blog-1])
- [Gnirehtet 2: our reverse tethering tool for Android now available in Rust][medium-2]
- [Gnirehtet rewritten in Rust][blog-2-en] ([French version][blog-2-fr])

[medium-1]: https://medium.com/@rom1v/gnirehtet-reverse-tethering-android-2afacdbdaec7
[blog-1]: https://blog.rom1v.com/2017/03/gnirehtet/
[medium-2]: https://medium.com/genymobile/gnirehtet-2-our-reverse-tethering-tool-for-android-now-available-in-rust-999960483d5a
[blog-2-en]: https://blog.rom1v.com/2017/09/gnirehtet-rewritten-in-rust/
[blog-2-fr]: https://blog.rom1v.com/2017/09/gnirehtet-reecrit-en-rust/
