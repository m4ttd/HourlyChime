# Flip Cover

Makes a "clear view / mirror" flip case behave like a smart cover, without the
vendor's app or access code. Android 9 or newer.

- **Cover closes:** the phone locks (exactly like pressing the power button, so
  fingerprint and face unlock still work) and a big clock, date and battery level
  shows through the cover for a few seconds.
- **Power button with the cover closed:** shows the clock again.
- **Cover opens:** the screen turns on at your lock screen.

## How it works
The case has no electronics that an app can talk to, and the vendor's server
that checked the access code is gone. Flip Cover uses the phone's proximity
sensor (the dot next to the earpiece), which the cover's flap sits on when closed.
Nothing happens during phone calls, and the sensor must stay covered for a moment
(adjustable) so a passing hand doesn't lock the phone.

## Install
1. Download `FlipCover.apk` from this repository's Releases page and open it on the
   phone. Allow "Install unknown apps" when asked.
2. Open Flip Cover and tap **Turn on Flip Cover in Accessibility settings**, then
   Installed apps → Flip Cover → On. (An accessibility service is the only way an
   app can lock the phone like the power button. It reads nothing on screen.)
3. If Android says it's a *restricted setting*: App info → ⋮ → **Allow restricted
   settings**, then repeat step 2.
4. On Samsung, set Battery to **Unrestricted** in App info so it isn't put to sleep.
5. Use the **Test** line in the app to check the cover reads CLOSED when shut.

## Build
The GitHub workflow `.github/workflows/flipcover.yml` builds it on every push.
Or open this `FlipCover` folder in Android Studio and Build > Build APK(s).
