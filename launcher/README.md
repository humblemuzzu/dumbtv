# dumbtv home

A home screen for Fire TV that does one job: show your apps and your HDMI inputs.

<p align="center">
  <img src="../docs/assets/screens/home.png" alt="dumbtv home: a clock, an Apps row and an Inputs row" width="720">
</p>

- **169 KB.** Plain Java and Android views. No AndroidX, Kotlin, Compose, Play
  Services or any other library.
- **No network.** There is no `INTERNET` permission, so Android will not let it
  open a connection.
- **One permission on Fire OS 7 and 8: run at startup.** personalDNSfilter only
  takes a restart request from an app holding it, and dumbtv home uses it for
  nothing else: when Android kills the filter under memory pressure, dumbtv home
  starts it again (on HOME, at boot and every 15 minutes). Fire OS 6 adds usage
  access and task order for the Keeper below, both limited to Android 8.1 and
  earlier. Check: `aapt2 dump permissions dumbtv-home.apk`.
- **No ads, no recommended rows, no account, no analytics, no update checks.**
- About 70–80 MB of memory with the home screen showing (77.4 MB total, 2.1 MB
  Java heap on an AFTGRO001 running 1.15), about 37 MB while an app plays.

## Install

You need `adb` and a TV with ADB debugging on.

```sh
adb connect <tv-ip>:5555         # accept "Allow USB debugging?" on the TV
./launcher/install.sh            # download, check the SHA-256, install, take over HOME
```

The APK comes from this repository's
[releases](https://github.com/humblemuzzu/dumbtv/releases/latest), and `install.sh`
refuses it if the checksum differs from the one in `version.env`. Installing the
APK by hand works, but HOME only switches over once `install.sh` (or
`scripts/launcher.sh`) has set up the HOME hook described below.

Undo: `./launcher/install.sh --undo` gives HOME back to Amazon's launcher.

## Using it

| Remote | Does |
|---|---|
| OK | open the app, or switch to the input |
| Hold OK, or ☰ Menu | Move, Rename, Icon (with an icon pack chosen), Hide, App info |
| With Child lock on: hold ☰ Menu for 3 s | Options |
| Move mode | ◀ ▶ moves the tile, ▲ ▼ moves it a line in the grid, any other key drops it |
| Up from the top row | Options and Settings |
| Back on the home screen | jump to the first tile |
| On an input: Back | back to the home screen |
| On an input: ☰ Menu | show the input's name again |
| Hold HOME | Fire OS quick menu (Amazon's, unchanged) |

**Settings on Fire OS 6, and on Fire OS 7 with an older Amazon home app,** opens a short list because Amazon's settings page draws its first row off the top of the screen there (#77). The list shows the sections other apps can open directly: Notifications, Network, Applications, Equipment Control, Controllers & Bluetooth Devices and Device & Software. Sections the TV lacks are left out. **All settings…** opens Amazon's settings row for the rest (Display & Sounds, Preferences, Accessibility and more), which need Amazon's own signature to open. Like Preferences › Open Amazon home screen, it stays on Amazon's home until you open an app.

Elsewhere the Settings button opens Amazon's settings page. On Fire OS 7, `com.amazon.tv.launcher` version 724014210 and older get the list. To check the version: `adb shell dumpsys package com.amazon.tv.launcher | grep versionCode`.

**Options** shows categories on the left and the selected category’s settings on the right. Press ▲ or ▼ to browse categories, then ▶ or OK to enter one. Within its settings, ◀ or ▶ changes the selected value; OK also cycles it. Press Back to return to the same category.

| Setting | Choices |
|---|---|
| Accent | white, blue, cyan, green, amber, red, pink, violet |
| Tiles › Size | small, medium, large |
| Tiles › Layout | rows, or a grid that wraps to as many columns as fit |
| Home position | top (default), bottom: the clock, Options and Settings stay at the top and the rows (with the library banner) move down to the bottom edge, leaving the middle of the screen to the background. Rows that fill the screen anyway stay where they are and scroll as with top |
| Apps › Order | your order, or recently used: the apps row re-sorts on each return home, newest first. It counts apps opened from dumbtv home, plus apps opened any other way (voice, another app) on Fire OS 6, where the launcher already has usage access. Apps never opened keep your order after the rest |
| All apps section | hidden (default), visible: a separate alphabetical list of every launchable app below your pinned apps. Child lock hides this section |
| App names | on focus, always, never |
| Preferences › Clock format | system default, 24-hour, 12-hour |
| Memory meter | hidden, visible: free memory under the date, with a bar of what is in use; amber, with "running low", when Android reports low memory or under 15% is free. It only shows the numbers: it closes and frees nothing, and needs no permission |
| Inputs section | visible, hidden |
| Inputs to show | choose which inputs appear on the home screen |
| Open inputs with | Automatic, the TV's app, dumbtv home (see below) |
| Appearance › Mode | Color, Image, Video or Aurora. The settings below Mode change with your selection. |
| Color | Black, Graphite, Midnight or Adaptive. Adaptive takes its color from the focused app. |
| Image | Set the wallpaper dim level, turn Adaptive tint on or off, choose a rotation or skip to the next wallpaper. See [Wallpapers](#wallpapers) for where to put images. |
| Video | Loop `background.mp4` without sound. Dim adjusts how dark it looks behind the tiles. |
| Aurora | Slow-moving lights in colors drawn from the focused app. Dim adjusts their brightness. |
| Child lock | off, on: hides Options and Settings and turns off Hold OK and ☰ Menu on tiles, so the home screen only opens apps and inputs (see below) |
| Tiles › Style | original (default), Afterglow: uppercase names inside the tile, a brand-color fade into black, a grayscale installed app icon in the corner, and a thin focus border |
| Tiles › Fill | solid (default), see-through: what input tiles and apps without a TV banner sit on. See-through is the corner chips' faint fill, so the background shows around the icon, and a focused input fills with the accent like a chip; solid is the dark card. Banners cover the tile either way |
| Button style | text (default) or icons for Options, Settings and Art (when enabled). In icon mode, the button name appears on focus |
| Library banner | visible (default), hidden. It only appears once a library folder holds titles (see below) |
| Icon pack | off, or an installed icon pack; reads "None installed" until one is ([Icon packs](#icon-packs)) |
| Appearance › Layout › Art button | hidden (default) or visible: the button opens [Art mode](#art-mode) |
| Appearance › Layout › Art mode clock | off (default), time, or time and date: the clock appears over the paintings both from the Art button and as the screensaver. It follows Preferences › Clock format |
| Appearance › Layout › Art mode: new picture every | automatic (default: three minutes as the screensaver, five from the Art button), or 1, 2, 3, 5, 10, 15 or 30 minutes for both |
| Appearance › Layout › Power menu button | hidden (default) or shown: the button next to Options opens the system power menu via Guard's global action (no window content read), or My Fire TV / About without Guard. On Fire OS 7, Amazon's dialog renders dark text on a dimmed panel |
| Preferences › Sleep after | system default, 5 min to 3 h, or Never. Home keeps the screen awake for at least that long after you return Home or press a key; the normal screen timeout applies afterward. Never keeps Home awake indefinitely. Leaving Home releases the hold without changing device-wide sleep settings |

Icons are loaded at the highest density the app ships, so they stay sharp at tile size.

**Apps › Pinned apps** selects the apps on the home screen. Apps without a TV banner, like the Appstore, start hidden; tick them to add them. **Apps › Restore defaults** resets order, names, picked icons and hidden tiles. **Inputs › Inputs to show** selects the input tiles. Under **Preferences**, **Export for adb** saves a copy of the settings and **Open Amazon home screen** returns to Amazon's launcher until you open an app.

At the bottom of Preferences, a read-only **Build information** box shows the installed APK's version, Git branch and commit, clean/dirty working-tree state, UTC build date, minimum SDK, and the current device's manufacturer and model. The device is read from Android at runtime; the other values are captured by `build.sh`.

The home and Art mode clocks hide the time and date while the TV's system clock is
earlier than the installed APK's build time, as can happen just after a power-off
boot. They reappear when the system clock catches up, including after a time change.
Offline, they stay hidden while the clock remains before the build time. This is
only a lower-bound check: it cannot detect an incorrect time after the build date
or guarantee that the system clock has synchronized.

**All apps** is optional. Turn on Apps › All apps section to keep the current Apps section as **Pinned apps** and add **All apps** below it, in either rows or grid layout. The full list includes unpinned apps and apps without TV banners; apps with no launcher entry are not listed. Hold OK or press Menu on an app there to Pin or Unpin it, Rename it, or open App info. The full list stays alphabetical; your custom or recently-used order applies to pinned apps only. Apps › Pinned apps still selects those pins. Turning the section off preserves them.

Up and down move between nonempty sections and remember a separate focused tile
in each. Back and HOME return to the first pinned app, or the first app in All
apps if nothing is pinned. Child lock hides All apps and disables tile menus, so
apps hidden from the pinned section stay hidden from this screen while it is locked.

**Afterglow** changes app tiles only, in both rows and grid layouts. Select it in
Options or set `tile_style=afterglow` in `home.conf`. The name remains visible inside
each tile regardless of the App names setting; input tiles are unchanged.
Known apps use locally defined colors; other apps use the selected accent.
Corner icons come from installed apps, so no brand-logo files or downloads are
needed. Missing icons still leave the name visible. Switching back to Original
restores the normal banners and App names behavior. Background and layout remain
separate choices.

| Grid layout | Adaptive background | Adaptive tint |
|---|---|---|
| ![Grid layout](../docs/assets/screens/grid.png) | ![Adaptive background](../docs/assets/screens/adaptive.png) | ![Adaptive tint](../docs/assets/screens/tint.png) |

## HDMI inputs

**Options › Inputs › Open inputs with** decides what an input tile does:

- **Automatic** (default): the TV's own app, when exactly one app other than
  Amazon's Live TV claims the input; otherwise the launcher's own screen. Amazon's
  Live TV claims every input and then opens its settings or a channel scan.
- **The TV's app**: always hand the input to the TV's app, as releases up to 1.1
  did.
- **dumbtv home**: always use the launcher's own screen. It uses Android's public
  `TvView`: the picture, the input's name for a moment, and "No signal" when nothing
  is connected. Back returns to the home screen, and HOME releases the input at
  once. Nothing new is requested to do this.

On a Fire TV Edition television with a tuner, the row ends with a **Live TV** tile. It
opens Amazon's Live TV on the last channel watched, with its guide and channel up and
down, or its channel scan when no channels are set up yet. It is not affected by
**Open inputs with**, and hides, renames and moves like any other input.

### Open an input on wake or when idle

For a TV that mostly shows one source (a Chromecast, a cable box):

- **Options › Inputs › Start on** chooses whether the TV wakes to the home screen or directly to an input (HDMI 1, Chromecast, Live TV, etc.). Saved as `wake_input` in [the settings file](#the-settings-file). The HOME guard sees the wake on Fire OS 7 and 8, and the Keeper on Fire OS 6. On Fire OS 6 a wake by HDMI-CEC (a source such as an Apple TV turning the TV on) opens the input too: the Keeper replaces Amazon's loading screen, which on some TVs waits 15 s for an input switch that never comes.
- **Options › Inputs › Switch delay** chooses when Home switches to the startup input: **Off**, **Instant**, or after 1 to 30 minutes with no key pressed. Set the delay below the screensaver delay (5 minutes by default in Settings) to show the input's own picture, such as a Chromecast's ambient photos, instead of the screensaver. HOME still returns to the home screen. **Instant** switches as soon as Home appears; press Back on the input to keep Home up until the TV next turns on. Saved as `idle_input` in the settings file. `idle_pause=off` stops the idle switch, and `idle_pause=<epoch ms>` stops it until then.

## Child lock

For a TV children use. **Options › Preferences › Child lock › On** hides the Options and Settings buttons and turns off Hold OK and ☰ Menu on tiles, so nobody can move, rename or hide a tile, or reach App info, from the home screen. Apps and inputs open as usual.

To change something, **hold ☰ Menu for 3 seconds** on the home screen: Options opens,
and Child lock › Off brings everything back. A short press does nothing. Over adb,
`lock=off` in `home.conf` does the same.

It keeps small hands out of dumbtv home; it is not a PIN, and it cannot lock what
Fire OS owns. Holding HOME still opens Fire OS's own quick menu (on a Fire TV Edition
TV: Inputs, Apps, Picture, Sound, Sleep Timer), and a remote's app buttons, or its
Settings button where it has one, still work. A PIN on dumbtv's buttons would leave
those doors open just the same. Fire OS has its own Parental Controls
under Settings › Preferences, which use your Amazon PIN; dumbtv leaves them alone.

## Icon packs

dumbtv home can show your apps with the pictures of an installed icon pack: TV icon
packs in the ADW/Nova format, like those made for launchers such as Projectivy.
Nothing changes until you install one; dumbtv itself ships and downloads no icons.

1. Install the pack, for example with Downloader or `adb install`.
2. Pick it under **Tiles › Icon pack**. Until a pack is installed, the row reads
   "None installed".

Each app then gets the pack's picture, found by the app's activity, then its package,
then a picture named after the app (`YouTube` → `youtube`). That last step finds icons
in TV packs mapped for Google TV package names, which Fire TV apps do not share. Apps
the pack has nothing for keep their own art. The pack's banners fill the tile.

**One app's icon.** Hold OK (or press ☰ Menu) on its tile and pick **Icon**. The picker
shows every icon of the chosen pack, those named like the app first; type in the filter
to narrow it down. **Automatic** goes back to the pack's choice; **App's own picture**
keeps the app's art. The choice is saved in `home.conf` as
`icon.<package>=<pack>/<icon>`.

**Switching packs.** A picked icon belongs to its pack and only counts while that pack
is chosen. Pick another pack, or Off, and every tile follows it; nothing needs fixing by
hand. Go back to the first pack and its picked icons return. If the chosen pack is
uninstalled, the tiles show their own art and the row shows Off until it is installed
again.

**What a pack is.** An app that answers a launcher's theme request
(`org.adw.launcher.THEMES` or `com.novalauncher.THEME`) and carries an appfilter, the
list that maps apps to its pictures. Both are needed: themes and wallpaper apps answer
the request too, but have no appfilter.

**Nothing of the pack runs.** dumbtv home only reads its pictures, and still has no
internet permission. You never need to open the pack's own app, and you can switch it
off; its pictures still work:

```sh
adb shell pm disable-user --user 0 <pack package>
```

The icons are the pack author's, under the pack's licence.

### Make a pack for your own apps

Some apps ship art that makes a poor tile. On UK Fire TVs, for example
([#276](https://github.com/humblemuzzu/dumbtv/issues/276)):

- **A splash screen as the banner.** BBC iPlayer and Channel 4 give their 1920x1080
  loading screen as `android:banner`, so the tile is a small logo in a big dark card.
- **A square banner.** 5 gives the same square picture as banner and icon. Since 1.15
  it is drawn as a centred icon instead of stretched, but it is still small on a card.
- **No banner.** The Appstore has only an icon, centred on a card.

A pack of your own fixes these, made from the art already inside the apps. The
pictures are the apps' logos, so keep the pack for your own TVs. It needs the
`aapt2`, `zipalign` and `apksigner` from [Build it yourself](#build-it-yourself);
no Java code is compiled.

**1. Find the app's art.** Pull the app's APK and ask aapt2 what it uses:

```sh
adb shell pm path uk.co.bbc.iplayer        # prints package:/data/app/.../base.apk
adb pull /data/app/.../base.apk iplayer.apk
aapt2 dump badging iplayer.apk | grep -E "^application:|launchable-activity"
```

The `application:` line names the files of `icon=` and `banner=`. The
`leanback-launchable-activity` line (or `launchable-activity`, for apps without
one) gives the activity for the appfilter. To see every size of a picture, look it
up by its name, then copy the biggest out:

```sh
aapt2 dump resources iplayer.apk | grep -A6 "drawable/ic_launcher$"
unzip -p iplayer.apk res/drawable-mdpi-v4/ic_launcher.png > iplayer-icon.png
```

A file ending in `.xml` is a vector: `aapt2 dump xmltree --file <file> app.apk`
prints its size, colours and paths.

**2. Make 16:9 pictures.** A picture wider than 4:3 fills the tile, and tiles decode
it at up to 480x270, so 512x288 or bigger is plenty. What worked for the four apps
above:

- iPlayer: its 512x512 icon, cropped to the middle 512x288.
- Channel 4: its icon (`ic_launcher`) is already a 1280x720 banner; use it as it is.
- 5: its square vector on a 16:9 canvas (below).
- Appstore: its icon, padded with white to 16:9.

On a Mac, `sips` does the cropping and padding:

```sh
sips -c 288 512 iplayer-icon.png --out res/drawable-nodpi/iplayer.png
sips -p 512 910 --padColor FFFFFF appstore-icon.png --out res/drawable-nodpi/appstore.png
```

With ImageMagick, `magick in.png -gravity center -background white -extent 512x288
out.png` does either. For a square vector, widen its viewport to 16:9, fill the new
width with its background colour and move its paths to the middle. A 108x108 icon
becomes 192x108, shifted by (192 - 108) / 2 = 42, saved as `res/drawable/my5.xml`:

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="320dp" android:height="180dp"
    android:viewportWidth="192" android:viewportHeight="108">
    <!-- the icon's background colour, across the whole width -->
    <path android:fillColor="#ff000000" android:pathData="M0,0h192v108h-192z" />
    <group android:translateX="42">
        <!-- the icon's own <path> lines, from aapt2 dump xmltree -->
    </group>
</vector>
```

**3. Map the apps.** `res/xml/appfilter.xml` gives each app's activity its picture,
by file name without the extension:

```xml
<resources>
    <item component="ComponentInfo{uk.co.bbc.iplayer/uk.co.bbc.MainActivity}" drawable="iplayer" />
    <item component="ComponentInfo{com.channel4.ondemand/com.channel4.ondemand.Channel4Activity}" drawable="channel4" />
    <item component="ComponentInfo{com.mobileiq.demand5/com.channel5.my5.tv.ui.splash.view.SplashActivity}" drawable="my5" />
    <item component="ComponentInfo{com.amazon.venezia/com.amazon.venezia.grid.AppsGridLauncherActivity}" drawable="appstore" />
</resources>
```

**4. Build it.** Next to `res/`, an `AndroidManifest.xml` with no code, no permissions
and no launcher entry, so the pack gets no tile of its own:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="local.my.tiles">
    <application android:label="My tiles" android:hasCode="false">
        <activity android:name=".Pack" android:exported="true">
            <intent-filter>
                <action android:name="org.adw.launcher.THEMES" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

Then, in that folder:

```sh
SDK=${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}
BT=$SDK/build-tools/34.0.0
export PATH="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}/bin:$PATH"   # keytool, apksigner
"$BT/aapt2" compile --dir res -o res.zip
"$BT/aapt2" link -o unsigned.apk -I "$SDK/platforms/android-25/android.jar" \
  --manifest AndroidManifest.xml --min-sdk-version 25 --version-code 1 res.zip
"$BT/zipalign" -p -f 4 unsigned.apk aligned.apk
keytool -genkeypair -keystore tiles.keystore -alias tiles -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=My tiles"
"$BT/apksigner" sign --ks tiles.keystore --out my-tiles.apk aligned.apk
adb install my-tiles.apk
```

Pick **My tiles** under **Tiles › Icon pack**. Keep `tiles.keystore`: a new version
of the pack, with `--version-code 2` and `adb install -r`, must be signed with the
same key.

## Languages

dumbtv home follows the TV's language: English, French, German, Italian, Portuguese (Brazil)
and Spanish so far.
Any other language, and any string a translation lacks, shows in English.

To add one, copy `res/values/strings.xml` to `res/values-<code>/strings.xml` (for
example `values-fr`) and translate the text between the tags. Leave out `app_name` and
`guard_label`: `scripts/accessibility.sh` finds the HOME service by that label, so it
stays English. Keep `%s` and `%d` as they are, and keep option values short, since they
share a row with their name.

## The settings file

Everything lives in one text file on the TV:

```
/sdcard/Android/data/tv.dumbtv.home/files/home.conf
```

```ini
# white blue cyan green amber red pink violet, or #RRGGBB
accent=blue
# small medium large
tiles=medium
# rows grid
layout=rows
# top bottom
position=top
# custom recent (recent = newest first; the history stays in the app's private storage)
order=custom
# off on (Child lock hides this section)
all_apps=off
# focus always never
labels=focus
# auto 24h 12h
clock=auto
# off on
memory=off
# default, minutes (5, 10, 15, 20, 25, 30, 40, 50, 60, 120, 180), or always
keep_screen_on=default
# on off
inputs=on
# auto tv home
switch=auto
# home, or an input's id (Options › Inputs › Start on)
wake_input=home
# off, instant, or minutes on the home screen before wake_input opens (Options › Inputs › Switch delay)
idle_input=off
# unset, off, or an epoch time in ms until which idle_input waits
idle_pause=
# black graphite midnight image adaptive adaptive-tint aurora video
background=black
# 0 20 40 60 80, image, aurora and video backgrounds only
dim=40
# off visit hourly daily daytime (visit = every return to the home screen)
rotate=off
# off on
lock=off
# off on (the Art button)
art=off
# off on date (the time, or the time and date, over Art mode; follows clock)
art_clock=off
# auto 1 2 3 5 10 15 30 (minutes per picture in Art mode; auto = 3 as the screensaver, 5 from the Art button)
art_every=auto
# off on (the Power menu button)
restart=off
# off, or an installed icon pack's package
icon_pack=off
icon.com.stremio.one=com.example.iconpack/stremio
apps.order=com.amazon.firetv.youtube,org.videolan.vlc
apps.hide=org.videolan.vlc
apps.show=com.amazon.venezia
inputs.hide=com.droidlogic.tvinput/.services.AV1InputService/HW1
name.com.droidlogic.tvinput/.services.Hdmi2InputService/HW6=PS5
```

The Appearance modes use the same `home.conf` values as before: Color uses `black`, `graphite`, `midnight` or `adaptive`; Image uses `image` or `adaptive-tint`; Video and Aurora use `video` and `aurora`. Existing files need no changes.

Comments go on their own line. Back it up with `adb pull`, restore it with
`adb push`; changes apply the next time the home screen comes back.

### Wallpapers

No permission is needed: the launcher reads its own folder.

The quickest way, on any Fire OS, is `scripts/wallpaper.sh` from the computer. It crops
each image to the TV's screen and scales it to its size when ImageMagick (`magick`) is
installed, pushes the images to the media folder below, and turns the image background
on:

```sh
./scripts/wallpaper.sh ~/Pictures/*.jpg                              # one or several
./scripts/wallpaper.sh --rotate hourly --dim 20 --shuffle *.png      # rotate in a random order
./scripts/wallpaper.sh --replace --crop top portrait.jpg             # drop the old ones first
```

By hand:

- **One wallpaper:** push it as `wallpaper.jpg` (or `.jpeg`, `.png`, `.webp`) into
  the folder above and set `background=image`.
- **Several:** push them into a `wallpapers/` subfolder, with any names, and pick a
  rotation. While that folder has images, `wallpaper.jpg` is ignored.

```sh
adb shell mkdir -p /sdcard/Android/data/tv.dumbtv.home/files/wallpapers
adb push *.jpg /sdcard/Android/data/tv.dumbtv.home/files/wallpapers/
```

### Library banner

A wide banner above the apps row for a few titles the owner picks: the picture
cross-fades to the next title every 8 seconds with a slow zoom. Up from the apps row
selects it, ◀ ▶ steps through the titles and OK opens the title in its app. Nothing is
downloaded: the pictures and the list are pushed from a computer, like wallpapers.

`library/library.conf` in the settings folder lists one title per line, and the
pictures sit beside it:

```
# image | title | app package | deep link (optional) | key=value extras (optional)
castle.jpg   | Castle   | com.hulu.plus     | https://www.hulu.com/series/castle-30fb4e12-5a72-4fe6-85ff-ddb5e88d1a65
seinfeld.jpg | Seinfeld | com.netflix.ninja | https://www.netflix.com/title/70153373
```

- The deep link is sent to that app only. When the app does not answer it, the app
  opens on its own home screen. Lines whose picture is missing, or whose app is not
  installed, are skipped.
- Links that open the title's page, checked on a Fire TV Stick (AFTSSS, Fire OS 7):
  Netflix `https://www.netflix.com/title/<id>`, Hulu `https://www.hulu.com/series/<slug-id>`,
  HBO Max `https://play.hbomax.com/show/<id>` and `/movie/<id>` (the id from an
  hbomax.com address), Paramount+ `https://www.paramountplus.com/shows/<name>/` and
  `/movies/video/<id>/`. `adb shell cmd package resolve-activity -a
  android.intent.action.VIEW -d <link> <package>` shows whether an app takes a link.
- A title can open Amazon's home (`com.amazon.tv.launcher`), with or without a link of
  its own. As with Preferences › Open Amazon home screen, HOME then stays on Amazon's home
  until you open an app.
- Wide pictures work best; the banner crops to about 3.8 : 1. Only the picture on
  screen and the one fading in are held in memory.

`scripts/library.sh [--dry-run] [-y] <folder>` takes a folder with `library.conf` and
the pictures, crops each picture to the banner (with ImageMagick where it is installed,
else `sips` on macOS, else not at all; an optional `crop.conf` of `image fraction` lines
moves the crop, 0 top to 1 bottom), asks before it replaces the TV's library folder, and
returns to the home screen so the banner reloads. Pictures must sit beside
`library.conf`; a name with a `/` is skipped.

### Art mode

Paintings on the whole screen, as on a picture-frame TV. With **Appearance › Layout › Art button** set to Visible, an Art button sits next to Options. Art mode can also be the TV's screensaver. A new painting fades in through black every five minutes (three as the screensaver). ◀ ▶ step through the paintings; any other key goes back. **Appearance › Layout › Art mode: new picture every** (`art_every`) sets one interval for both, from 1 to 30 minutes. The title shows for six seconds after each change. Nothing is downloaded and no permission is added: the pictures are pushed from a computer.

With **Appearance › Layout › Art mode clock** enabled (`art_clock=on`, or `date` for the date as well), the time sits in the top left corner, away from the caption, over a soft vignette that keeps it readable on a light picture. It follows Preferences › Clock format (system, 24-hour or 12-hour), stays put while the paintings fade, and changes on the system's minute tick, so nothing else is redrawn or woken.

The pictures go in `art/` in the media folder, with an optional `art.txt` beside them,
one line per picture, tab separated:

```
# file	title	artist	date
wave.jpg	The Great Wave off Kanagawa	Katsushika Hokusai	c. 1831
nighthawks.jpg	Nighthawks	Edward Hopper	1942
```

```sh
adb shell mkdir -p /sdcard/Android/media/tv.dumbtv.home/art
adb push *.jpg art.txt /sdcard/Android/media/tv.dumbtv.home/art/
```

- Without `art.txt`, every picture in the folder shows, without a caption. Lines whose
  picture is missing are skipped, and so are names with a `/` or `\`, or that start
  with a dot.
- Pictures fill the screen and are cropped to it around their centre, so 16:9 ones
  show whole. The order is shuffled each time Art mode opens.
- On a 4K panel the painting is drawn at 3840x2160: Fire OS draws apps at 1920x1080,
  so the picture goes to a SurfaceView with the panel's own buffer size, which the
  compositor shows pixel for pixel, as it does video. One picture is decoded at a time.

**As the screensaver.** Fire OS lists only Amazon's screensaver in its menu, so it is
chosen over adb:

```sh
adb shell settings put secure screensaver_components tv.dumbtv.home/tv.dumbtv.home.ArtDream
```

It starts when Amazon's would, after the system setting `screen_off_timeout`, and the TV
still goes to sleep at the secure setting `sleep_timeout`. Back to Amazon's:

```sh
adb shell settings put secure screensaver_components com.amazon.ftv.screensaver/.app.services.ScreensaverService
```

### Fire OS 8: where adb can write

On Fire OS 8 (Android 11) `/sdcard/Android/data/<app>` is closed to `adb`: listing,
reading and pushing all fail with `Permission denied`, so none of the commands above
work there. The launcher also looks in its own media folder, which `adb` can still
write:

```
/sdcard/Android/media/tv.dumbtv.home/home.conf
/sdcard/Android/media/tv.dumbtv.home/wallpapers/
```

```sh
adb shell mkdir -p /sdcard/Android/media/tv.dumbtv.home/wallpapers
adb push *.jpg /sdcard/Android/media/tv.dumbtv.home/wallpapers/
adb push home.conf /sdcard/Android/media/tv.dumbtv.home/home.conf
```

Wallpapers are read from both folders, in name order. A settings file pushed there
is applied once, the next time the home screen comes back, and wins over what the TV
has; what was applied is remembered, so the same push is not applied twice and a
later change in Options is not overwritten by it.

To back the settings up there, pick Preferences › Export for adb. It
writes a copy named `home-export.conf`, which the launcher never reads, so it is
not taken for a push. Push it back as `home.conf` to restore it:

```sh
adb pull /sdcard/Android/media/tv.dumbtv.home/home-export.conf home.conf
adb push home.conf /sdcard/Android/media/tv.dumbtv.home/home.conf
```

`rotate=daytime` matches wallpapers to the time of day by name: `morning` or `day`
(06:00 to 13:00), `afternoon` or `evening` (13:00 to 20:00), `night` (the rest), as
in `morning-coast.jpg`.

`background=adaptive` takes a dark colour from the focused app's artwork.
`background=adaptive-tint` keeps the wallpaper and adds a light wash of that
colour; without a wallpaper it shows graphite.

`background=aurora` draws slow-drifting light in colours taken from the focused app
(a green-to-violet night sky for inputs and grey icons). No files; `dim` applies. It
runs only while the home screen is in front and holds still when animations are off.
It has a cost on a small TV: on a Fire TV Edition television with 1.4 GB of RAM it drew
about 30 frames a second using about a third of one core while the home screen showed,
and nothing once an app was in front.

`background=video` loops `background.mp4` from the settings folder, muted, behind the
rows. It plays only while the home screen is in front (the decoder is free for whatever
opens next) and resumes where it stopped. Use 1080p H.264 High@4.1: an x265 HEVC
encode decoded no frames on a Fire OS 8 MediaTek TV (AFTHY7ABBA). `dim` applies.

```sh
adb push loop.mp4 /sdcard/Android/media/tv.dumbtv.home/background.mp4
```

## How HOME works on Fire OS

Fire OS has no working "default launcher" setting, and Amazon's launcher is a
protected package. Measured on a Fire OS 7 television:

1. **The HOME key cannot be intercepted.** Fire OS handles it before any
   accessibility key filter runs. So `Guard`, a small accessibility service, waits
   for Amazon's home window instead. It sees window changes only and reads no
   screen content.
2. **Android delays app launches for 5 s after HOME** (`APP_SWITCH_DELAY_TIME`),
   which is why other launchers flash Amazon's home. A launch fired by
   AlarmManager comes from `system_server` and is exempt.
   `install.sh` sets `min_futurity=0` so the alarm fires at once; `--undo` removes
   it. Up to Android 11 that is `settings global alarm_manager_constants`; Android
   12 and later ignore it and read `device_config` namespace `alarm_manager`.
3. **Amazon's home is covered before it draws.** `Guard` keeps an overlay ready,
   with no surface while idle so it costs nothing during video, and removes it once
   dumbtv home is on screen.
4. **Fire OS 8 (Android 11) only lets an app with a visible window start an
   activity.** The cover is that window, so `Guard` launches once it has drawn.

HOME from an app shows about 0.3 s of black, then this home screen.

### Fire OS 6

Fire OS 6.7 refuses third-party accessibility services, so it uses `Keeper`, a
small foreground service:

1. UsageStats (`appops set tv.dumbtv.home GET_USAGE_STATS allow`, granted by
   `install.sh`) tells it when Amazon's launcher comes to the front.
2. `ActivityManager.moveTaskToFront` brings dumbtv home back. That is not an
   activity launch, so the 5 s delay does not apply: under 0.25 s with a real
   remote.
3. At boot there is no dumbtv task yet, so the first start uses an alarm.

**Preferences › Open Amazon home screen** pauses the takeover until another app is
opened.

## Build it yourself

Needs JDK 17 and the Android SDK (`platforms;android-25`, `build-tools`). There is
no Gradle: `build.sh` runs aapt2, javac, d8, zipalign and apksigner directly, and
compiles against Android 7.1 so one APK runs on Fire OS 6, 7 and 8.

```sh
brew install openjdk@17
brew install --cask android-commandlinetools
sdkmanager "platforms;android-25" "build-tools;34.0.0"
./launcher/build.sh              # launcher/build/dumbtv-home.apk
./launcher/install.sh --build    # build, install, take over HOME
```

On Linux, set `ANDROID_HOME`; `build.sh` finds a JDK 17 in
`/usr/lib/jvm/java-17-openjdk` (Arch: `pacman -S jdk17-openjdk`). It prefers JDK 17
because build-tools 34's `d8` has crashed on classes from newer JDKs.

Your build is signed with a key `build.sh` creates on first run, and Android will
not update the release with it or the other way round. `install.sh` says so; back
up `home.conf`, then `adb uninstall tv.dumbtv.home`.

## Diagnostics

On Fire OS 7 and 8, `Guard` logs window events and state under the tag `dumbtv`
and keeps its last 40 timestamped lines in memory so they survive logcat
wraparound:

```sh
adb logcat -d -s dumbtv
adb shell dumpsys activity service tv.dumbtv.home/.Guard
```

On Fire OS 6, logcat uses the tag `dumbtvtest`. For problems at boot, when the
log has rotated by the time you can read it, the Keeper can also write a file that
survives reboots:

```sh
adb shell touch /sdcard/Android/data/tv.dumbtv.home/files/debug
```

While that file exists, log lines go to `files/keeper.log` in the same folder.
Delete both to stop.

## Files

| File | What it is |
|---|---|
| `src/.../Home.java` | the home screen: clock, Apps row, Inputs row, tile menu, move mode |
| `src/.../Tile.java` | one tile, drawn in a single `onDraw`: banner or icon, focus ring |
| `src/.../Grid.java` | the grid layout |
| `src/.../FocusColor.java` | the colour for the adaptive backgrounds |
| `src/.../Catalog.java` | which apps and inputs exist, and their order |
| `src/.../Item.java` | one app or input |
| `src/.../Input.java` | the built-in input screen (`TvView`) |
| `src/.../Config.java` | reads and writes `home.conf` |
| `src/.../Options.java` | the settings screen |
| `src/.../IconPack.java` | finds installed icon packs and reads their pictures |
| `src/.../IconPicker.java` | the screen that picks one app's icon |
| `src/.../IconMatch.java` | the icon pack text rules, kept free of Android for the host test |
| `src/.../Ui.java` | shared colours, text and sizes |
| `src/.../Guard.java` | the Fire OS 7 and 8 HOME takeover |
| `src/.../Keeper.java` | the Fire OS 6 HOME takeover |
| `src/.../Recent.java` | when each app was last opened, for Apps › Order › Recently used |
| `src/.../Hero.java` | the library banner: cross-fade, slow zoom, ◀ ▶ and OK |
| `src/.../Library.java` | reads `library/library.conf` and opens a title in its app |
| `src/.../AfterglowTile.java` | draws Afterglow app tiles using local brand colors |
| `src/.../Aurora.java` | animated aurora background behind the rows |
| `src/.../AuroraPalette.java` | color math for the aurora background, host-testable |
| `src/.../Backdrop.java` | loops `background.mp4` behind the rows |
| `src/.../BackgroundModes.java` | groups existing background values into Color, Image, Video and Aurora modes |
| `src/.../BrandColors.java` | local brand-color lookup table for Afterglow tiles |
| `src/.../Filter.java` | wakes `personalDNSfilter` on HOME, boot and a 15-minute alarm |
| `src/.../FireSettings.java` | section list for Fire OS 6 and older Fire OS 7 TVs (#77) |
| `src/.../GridGeometry.java` | column and spacing math for the grid, host-testable |
| `src/.../HomeRetry.java` | throttle/retry logic for rapid HOME bursts, host-testable |
| `src/.../Meter.java` | optional free-memory readout and used-RAM warning bar |
| `src/.../OwnWindow.java` | decides which own window events mean Amazon's home is gone |
| `src/.../ScreenHold.java` | optional minimum screen-awake timer while Home is resumed |
| `src/.../SettingsPage.java` | Fire OS 7 launcher version cutoff check for #77 |
| `src/.../Text.java` | resolves Options labels from localized `strings.xml` |
| `src/.../ArtView.java` | Art mode: `art/` and `art.txt`, the 4K SurfaceView, fade, caption, clock and interval |
| `src/.../ArtScreen.java` | Art mode from the Art button |
| `src/.../ArtDream.java` | Art mode as the screensaver |
| `src/.../BootReceiver.java` | restarts the Keeper after a boot or an update |
| `build.sh` | aapt2, javac, d8, zipalign, apksigner (generates `BuildInfo.java`) |
| `install.sh` | download and checksum (or `--build`), install, HOME hook, `--undo` |
| `version.env` | the version and the release's SHA-256, read by the three scripts |
| `release-check.sh` | checks that the version, the built APK and the GitHub release agree |
| `tests/ArtTest.java` | Art mode `art.txt`, clock and interval tests, run by CI |
| `tests/AuroraPaletteTest.java` | aurora color math tests, run by CI |
| `tests/BackgroundModesTest.java` | background mode grouping and round-trip tests, run by CI |
| `tests/FocusColorTest.java` | host-side test for `FocusColor`, run by CI |
| `tests/GridGeometryTest.java` | grid column and spacing tests, run by CI |
| `tests/HomeRetryTest.java` | HOME burst retry state machine tests, run by CI |
| `tests/MeterTest.java` | memory meter formatting and low-RAM tests, run by CI |
| `tests/OwnWindowTest.java` | Guard own-window filtering tests, run by CI |
| `tests/RecentTest.java` | host-side test for the Recently used order, run by CI |
| `tests/ScreenHoldTest.java` | minimum screen-awake timer tests, run by CI |
| `tests/SettingsPageTest.java` | Fire OS 7 Settings cutoff tests, run by CI |
| `tests/LibraryTest.java` | host-side test for `library.conf` parsing, run by CI |
| `tests/ConfigTest.java` | file import and failed-write recovery tests, run by CI |
| `tests/AppSectionsTest.java` | pinned, All apps and `isWide` banner tests, run by CI |
| `tests/IconMatchTest.java` | host-side test for the icon pack text rules, run by CI |

## Releasing

1. Bump `VERSION`, `VERSION_CODE` and `VERSION_NAME` in `version.env`.
2. `./build.sh`, copy `build/dumbtv-home.apk` to `build/dumbtv-home-<VERSION>.apk`,
   and put its SHA-256 in `version.env`.
3. Upload it as `dumbtv-home.apk` to a release tagged `launcher-v<VERSION>`.
4. `./launcher/release-check.sh` fails if the tag, the APK and the hash disagree.
   CI runs `--manifest` on every push.
