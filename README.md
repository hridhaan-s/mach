# Mach

The other day I was flying my drone and wondered what it was actually sending to my phone. So I watched the traffic from my laptop with Wireshark and Nmap, and worked out how the drone talks to its stock app, [Nabhyan](https://play.google.com/store/apps/details?id=com.lg.nabhyan). Nabhyan is a decent app for beginners, but I wanted more out of my drone and to test-pilot it up to its limits.

Mach is the app I built for that. It puts a cockpit-style heads-up display on top of the live feed, with real altitude, battery levels and an idea of how much flying time you have left. **The drone was already sending all of this to the phone. The original app just never showed it to you.**

**[Download the latest APK](https://github.com/hridhaan-s/mach/releases/latest/download/mach.apk)** for Android 10 or newer. Your phone will ask you to allow installs from your browser the first time.

![Mach in demo mode over a night city view: altitude, battery and link status on the HUD](screenshots/flight.png)

## What it does

The drone streams 720p H.264 over its own Wi-Fi network. Mach decodes that stream directly and draws the HUD over it. At the top you get the link quality (resolution, frame rate, bitrate and packet loss), the time, the drone battery, the remote's battery and an estimate of the minutes left. That estimate comes from how fast the battery has been dropping during this flight, and it keeps 15% in reserve so "0 min" still means you can land. I wanted the app to push you toward landing safely, not run the battery flat in the air.

On the left is the altitude card. It shows height in metres or feet, the climb rate and a small chart of the last minute. A tape on the right edge shows the same height with your limit marked in orange. You pick the limit in settings (10, 15, 20 or 30 m). When you get close to it the number turns orange, and over it a warning appears at the top. Mach also talks to you while you fly, so you don't have to look down at the phone. It notices on its own when you take off and when you land, and says so. It calls out your height every 5 m on the way up and warns you before you reach the limit. It also tells you when the battery hits 50, 30, 20 and 10 percent and when about two minutes of flying are left. When you land you hear how long the flight was and how high you went. Lost signal, the drone flying itself home, and starting or stopping a recording all get a callout too, and the urgent ones vibrate the phone as well.

![Settings panel open while the altitude warning is showing](screenshots/settings.png)

Recording saves the drone's H.264 stream straight into an MP4 without re-encoding it, so you get exactly what the camera sent. Photos are grabbed from the feed and lightly sharpened and color corrected if Enhance is on. The photo and record buttons on the physical remote work too. Everything lands in `Pictures/Mach` and `Movies/Mach`, and there's a gallery inside the app for looking back at it.

Cinematic mode crops the view to 2.39:1 with a film-style grade. Each recording also gets a graded widescreen copy saved next to the original. Under Learn there are guided shots like the dronie, rise reveal, push in and pull back. Each one tells you where to start and what to do with the sticks, and it can start and stop recording for you. There are also short practice drills for holding a hover and climbing smoothly.

![Cinematic mode with the diagnostics panel open](screenshots/cinematic.png)

Diagnostics shows everything happening on the link, from ports and codec details down to jitter and the raw telemetry fields. Every flight is also logged to a CSV file with altitude and battery readings, which helped a lot when working out what the raw numbers mean.

If the drone isn't around, demo mode uses the phone's camera, so you can try the interface on the ground.

## The drone

This is the drone Mach was built on. It started as a stock quad, and I opened it up and reworked it so it holds up better to crashes and hard landings.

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

Other drones from the same family that use the MJPEG stream on `192.168.28.1` aren't supported.

## Building

It's a regular Gradle project with Kotlin and Jetpack Compose. It targets Android 15 and runs on Android 10 or newer.

```sh
git clone https://github.com/hridhaan-s/mach.git
cd mach
gradle assembleDebug
```

You'll need JDK 17 or newer and the Android SDK. The APK ends up in `app/build/outputs/apk/debug/`. GitHub Actions also builds it on every push, so you can download it from the latest run under the Actions tab.

Release builds are signed with a key that isn't in this repo. Without it, `assembleRelease` falls back to the debug key, which is fine for your own phone.

## Notes

The top screenshot is the real app running in demo mode, with an aerial photo from [DroneXL](https://dronexl.co) in place of the camera feed and made-up flight data. The other screenshots are mockups drawn from the app's layout. None of them are captures from a real flight.

Altitude comes from the drone's barometer, which drifts. If the readout looks wrong, hover at a height you know and switch the raw unit in settings until it matches, or use Zero to reset it on the ground.
