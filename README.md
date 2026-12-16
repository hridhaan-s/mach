# Mach
![Mach in demo mode over a night city view: altitude, battery and link status on the HUD](screenshots/flight.png)

The other day I was flying my drone and wondered what it was actually sending to my phone. So I watched the traffic from my laptop with Wireshark and Nmap, and worked out how the drone talks to its stock app, [Nabhyan](https://play.google.com/store/apps/details?id=com.lg.nabhyan). Nabhyan is a decent app for beginners, but I wanted more out of my drone and to test-pilot it up to its maximum limits.

So I made Mach the app. It has a cockpit-style heads up display on top of the live feed, with real altitude, battery levels and an idea of how much flying time you have left. **The drone was already sending all of this to the phone. The original app just never showed it to you.** so I knew there much be more such things the drone must be sending to the app but they app wasn't rendering it so I knew I had to add some of those crazy features to this perhaps I made mach

**[Download the latest APK](https://github.com/hridhaan-s/mach/releases/latest/download/mach.apk)** for Android 10 or newer. 

Your phone might ask you to allow installs from your browser the first time.

## A tour of the app

### The flight screen

![The flight screen with every part labelled](screenshots/tour-main.jpg)

My drone streams 720p H.264 over its own Wi-Fi, and Mach renders all of this on top of the live video:

- **Link quality** (top left) shows where the video comes from, plus its resolution, frame rate and bitrate.
- **Time and phone battery** sit in the top middle.
- **Drone and remote battery** are top right, next to an estimate of the minutes of flying left. The estimate comes from how fast the battery has been dropping this flight, and it keeps 15% in reserve so "0 min" still means you can land.
- **The altitude card** shows your height in metres or feet, your climb rate and a chart of the last 60 seconds.
- **Flight time and max height** sit under it.
- **The height tape** on the right edge shows the same height, with your limit marked in orange.
- **Drone / demo** switches between the real drone and demo mode, which uses the phone's camera so you can try everything on the ground.
- **Enhance, grid and cinematic** are quick toggles for the camera looks shown further down that digitally enhance the quality making it really better and brighter it also removes Windiness from the video 
- **Photo and record** save from the drone's feed. The photo and record buttons on the physical remote work too.
- **Gallery** opens everything you've shot in high quality and even enhanced quality
- **Learn, diagnostics and settings** open the side panels below.

### Altitude warning

![Above the altitude limit: the warning banner, red number and orange limit line](screenshots/tour-alert.jpg)

You can pick a limit in settings (10, 15, 20 or 30 m). As you get close, the number turns orange. Go over it and a warning appears at the top, the number turns red, and the tape shows exactly where the limit is and so you know when to stop the drone 

### Grid and Enhance

![Rule-of-thirds grid and Enhance turned on](screenshots/tour-grid.jpg)

**Grid** draws rule-of-thirds lines to help you frame a shot. **Enhance** lightly sharpens and colour corrects the view, and photos you take with it on.

### Cinematic mode

![Cinematic mode turned on](screenshots/tour-cine.jpg)

Cinematic mode crops the view to 2.39:1 with a film-style colour grade and hides the height tape for a cleaner frame. Every recording also gets a graded widescreen copy saved next to the original.

### Clean view

![The HUD hidden, showing only the video](screenshots/tour-clean.jpg)

Tap anywhere on the video to hide the HUD, and tap again to bring it back.

### Settings

![Settings: flight, altitude sensor, camera and about](screenshots/tour-settings.jpg)

- **Altitude limit** sets where the warnings kick in.
- **Units** switches between metres and feet.
- **Voice callouts** turns the spoken alerts on or off (more on those below).
- **Raw unit** calibrates the barometer. Hover at a height you know, like 2 m, and pick the unit that makes the readout match.
- **Zero** sets your current height as the ground.
- **Cinematic mode, Enhance image and Grid** are the same toggles as on the flight screen.

### Diagnostics

![Diagnostics: link, video and telemetry](screenshots/tour-diag.jpg)

Diagnostics shows everything happening on the link. **Link** has the connection state, source and UDP ports. **Video** has the codec, resolution, frame rate, bitrate, frame size, keyframe interval, jitter, packet loss, frame and packet counts, and a 60-second bitrate chart. **Telemetry** has the update rate, altitude, raw unit, climb speed, both batteries, whether the motors are armed, and the fly mode. With the real drone connected, the raw telemetry fields show up at the bottom too.

### Learn

![Learn: guided shots and flying drills](screenshots/tour-learn.jpg)

Learn has seven guided cinematic shots: dronie, rise reveal, push in, pull back, pedestal down, fly over and orbit. Each one shows a small diagram of the move, how hard it is and how long it takes. Below them are three flying drills for practising control.

### Taking a guided shot

![A guided shot: the plan on the left, live coaching on the right](screenshots/tour-shot.jpg)

Open a shot to see the move drawn out, the target climb speed and three simple steps. Tap **Start take** and Mach counts down, starts recording for you and coaches your pace live ("climb a bit faster"), with a progress bar and the seconds left. At the end it gives you a smoothness score.

### Flying drills

![The hover hold drill running](screenshots/tour-drill.jpg)

The drills are **hover hold** (stay within ±0.3 m for 20 s), **step up, step down** (climb 2 m, hold, come back down, hold) and **smooth climb** (climb 3 m without going faster than 0.8 m/s). A card at the top gives live tips, a countdown and your progress while it watches your altitude.

### Gallery

![The gallery, with filters for photos, videos and cinematic](screenshots/tour-gallery.jpg)

Everything you shoot lands in `Pictures/Mach` and `Movies/Mach` and shows up here, grouped by day. You can filter by photos, videos or cinematic copies. It's empty in this screenshot because the emulator never had a real drone feed to save from.

### Waiting for the drone

![The flight screen while it waits for the drone](screenshots/tour-waiting.jpg)

When you switch to the drone and it isn't connected yet, Mach shows a card telling you to join its `NOT_...` Wi-Fi network, and the batteries stay blank until data arrives.

### What you can't see in a screenshot

- **Voice callouts.** Mach notices on its own when you take off and land, and says so. It calls out your height every 5 m on the way up, warns you before the limit, and tells you when the battery hits 50, 30, 20 and 10 percent and when about two minutes of flying are left. When you land you hear how long the flight was and how high you went. Lost signal, the drone flying itself home, and starting or stopping a recording get a callout too, and the urgent ones vibrate the phone.
- **Lossless recording.** Videos save the drone's H.264 stream straight into an MP4 without re-encoding, so you get exactly what the camera sent.
- **Flight logs.** Every flight is logged to a CSV file with altitude and battery readings.

## The drone

This is the drone Mach was built for and It started as a stock quad and I opened it up and reworked it so it holds up better to crashes and hard landings and made it look more Hacky with My Hack Club stickers 

![The drone at night with its red nose light on and green glow under the arms](photos/drone-night.jpg)

- The LED board is hot glued down at the corners, so vibration and crashes can't shake it loose.
- The wires are glued where they leave the connectors, so a hard hit doesn't yank them out.
- The battery bay and lower body are wrapped in an extra layer of blue tape that holds everything together.
- A brighter 5 mm red LED on the nose makes it easy to spot in the dark.
- The whole shell is covered in Hack Club stickers, taped over so they act as a laminated skin instead of peeling off.

<p>
  <img src="photos/drone-underside.jpg" width="49%" alt="Underside with the case open, LEDs lit, and a Hack Club Inside sticker">
  <img src="photos/drone-board.jpg" width="49%" alt="Close-up of the LED board with glued-down wiring">
</p>

![The camera gimbal under the Hack Club sticker wrap](photos/drone-camera.jpg)

## How it talks to the drone

The drone doesn't publish a protocol. I worked it out by reading how the stock app does it. The phone joins the drone's `NOT_...` Wi-Fi network and talks to it over UDP at `172.16.11.1`. One port starts the video, another receives it, and a third carries a heartbeat out and telemetry back. Mach only reads from the drone. You still fly with the physical remote.

## Building

It's a Gradle project with Kotlin and Jetpack Compose. It targets Android 15 and runs on Android 10 or newer.

```sh
git clone https://github.com/hridhaan-s/mach.git
cd mach
gradle assembleDebug
```

You'll need JDK 17 or newer and the Android SDK. The APK ends up in `app/build/outputs/apk/debug/`. GitHub Actions also builds it on every push, so you can download it from the latest run under the Actions tab.

Release builds are signed with a key that isn't in this repo. Without it, `assembleRelease` falls back to the debug key, which is fine for your own phone.

## Notes

All the screenshots are the real app running in demo mode on an emulator, with an aerial photo from [DroneXL](https://dronexl.co) in place of the camera feed and made-up flight data. None of them are captures from a real flight.

Altitude comes from the drone's barometer, which drifts. If the readout looks wrong, hover at a height you know and switch the raw unit in settings until it matches, or use Zero to reset it on the ground.
