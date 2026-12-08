# Hourly Chime

A tiny Android app (Android 8.0+) that plays a short chime at the top of every hour,
only during the hours and on the days you choose.

## Settings
- On/off switch, with the next chime time shown at the top
- From / to hour (both included, so 9 AM to 5 PM chimes at 9, 10, … 5)
- Days of the week, with Weekdays / Every day shortcuts
- 5 chime sounds (built into the app as synthesised tones), volume slider, test button
- Option to chime even when the phone is on silent (uses alarm volume)

## Build
**Android Studio:** open this folder, then Build > Build APK(s).

**GitHub (no software needed):** put these files in a new GitHub repository. The
included workflow builds the APK automatically; download it from the repository's
Actions tab under "HourlyChime-apk".

## Install
Copy the APK to the phone, open it and allow "Install unknown apps" when asked.
If chimes go missing on Samsung/Xiaomi/OnePlus phones, set the app's battery usage
to "Unrestricted" (there's a button for this in the app).
