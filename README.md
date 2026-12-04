# OWO Sentinel

**Anti-theft for Android: if someone swaps your SIM card, your phone texts you where it is.**

Part of the **OWO** family, alongside [OWO Planner](https://github.com/StarScientist7/owo-planner), [OWO Volt](https://github.com/StarScientist7/owo-volt), [OWO TIK](https://github.com/StarScientist7/owo-tik) and [OWO Buzz](https://github.com/StarScientist7/owo-buzz).

<p align="center">
  <img src="docs/screens/armed.png" width="36%">
</p>

## What it does

- **SIM watch:** learns your SIM cards, then checks them at every restart and about every 15 minutes, even before the phone is unlocked after a restart.
- **A new SIM (or no SIM twice)** = an **SMS to your trusted number** with the phone's location (Google Maps link) and battery, then a new report every 15 minutes for 24 hours.
- **Find it from any phone:** text `OWO LOCATE <your PIN>` to your phone and it replies with its location.
- **Encrypted reports** to a paired laptop (AES-GCM over ntfy.sh), using the companion `sentinel` script. SMS alerts and OWO LOCATE work without it.
- **Security-document look:** a guilloche seal that turns and gets an ARMED stamp, SIM cards drawn as ID cards, passport-style fields. Follows the phone's light / dark mode.
- **Meet OWO:** a little border officer in a peaked cap patrols the header. He inspects SIM cards with a magnifying glass, stamps CHECKED, keeps lookout with binoculars, radios in and dozes on the night shift. He salutes when you arm Sentinel, and in lost mode a red light flashes on his cap. Tap him to say hi, or pick him up and drop him.
- **A short tour** on first open, plus occasional "did you know?" tips.
- **Updates itself** when a new version is out. On free Wi-Fi it downloads the update in the background, so installing is one tap.

## Set up

1. Download from **[Releases](../../releases)**. Android 11+.
2. Tap the red banner and allow everything (location: **Allow all the time**), and keep the phone's **Location on**.
3. Type your **trusted number** and a **Locate PIN**, tap **Save**, then **Arm**.
4. **Send a test alert** to check it reaches you.

TECNO / Infinix / itel (HiOS): switch off **Background power saving** in Settings, or checks may wait until the screen is woken.

## Use it responsibly

Only use OWO Sentinel on your own phone. It sends the phone's location to the number you choose.

## Privacy

Your trusted number, PIN and SIM details stay on your phone. Alert reports are end-to-end encrypted, so only your paired laptop can read them. No account, no ads, no location tracking.

So the developer can see how many phones use OWO Sentinel (right now, and ever), the app sends a few **anonymous** numbers to the OWO stats server (Google Firebase):

- a random ID made on first launch (not linked to your name, number, Google account or phone serial)
- once a day: the app version, your country (from the mobile network or SIM, not GPS), phone model, Android version, how many times you opened the app, and how many alerts it sent that day
- while the app is on screen: a tiny "I'm here" ping every 3 seconds, so the live count stays accurate (about 2 MB per hour of screen time; nothing when the app is closed)

Only the developer can read these numbers.

## Support OWO ♥

OWO apps are free, with no ads, made by one person. If one of them made your day easier, a small tip helps keep them coming:

**MTN Mobile Money: 0780 449828**

## Licence

Code: [GPL-3.0](LICENSE). Fonts: IBM Plex Serif and Plex Mono (SIL Open Font Licence 1.1, see `app/src/main/assets/fonts/OFL.txt`).
