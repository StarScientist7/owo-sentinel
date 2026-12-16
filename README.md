# OWO Sentinel

**Anti-theft for Android: if someone swaps your SIM card, your phone texts you where it is.**

Part of the **OWO** family, alongside [OWO Planner](https://github.com/StarScientist7/owo-planner), [OWO Volt](https://github.com/StarScientist7/owo-volt), [OWO TIK](https://github.com/StarScientist7/owo-tik), [OWO Buzz](https://github.com/StarScientist7/owo-buzz), [OWO DROP](https://github.com/StarScientist7/owo-drop), and the desktop [OWO Match Centre](https://github.com/StarScientist7/DLS-match-centre).

<p align="center">
  <img src="docs/screens/armed.png" width="36%">
</p>

## What it does

- **SIM watch:** learns your SIM cards, then checks them at every restart and about every 15 minutes, even before the phone is unlocked after a restart.
- **A new SIM (or no SIM twice)** = an **SMS to your trusted number** with the phone's location (Google Maps link) and battery, then it keeps watching for 24 hours: an encrypted report to your paired laptop about every 15 minutes, and a fresh SMS at most every 2 hours (to save airtime).
- **Locks itself on a SIM swap:** the screen locks and shows a "This phone is lost" note with your trusted number.
- **Find it from any phone, by plain SMS (no internet needed):**
  - `OWO LOCATE <PIN>`: replies with the location
  - `OWO RING <PIN>`: rings loud for 2 minutes, even on silent
  - `OWO LOCK <PIN> <message>`: locks the screen and shows your message
  - `OWO FOUND <PIN>`: stops the ringing and removes the message
  - `OWO ERASE <PIN>`: erases the phone (**off by default**; turn on **Remote erase** in the app). It asks you to confirm with `OWO ERASE <PIN> CONFIRM` within 10 minutes, then sends one last location and resets the phone. This can't be undone.

  After a SIM swap, the alert SMS comes from the thief's SIM, so you know which number to text. After 5 wrong PINs it stops answering for 15 minutes, longer if someone keeps guessing.
- **Thief photo (optional):** when someone types a wrong unlock code twice, the front camera quietly takes their photo.
- **Last location before the battery dies:** at 10% it sends one last location.
- **Watch from a computer (optional):** see alerts, the map and thief photos live on any computer, with an alarm. See below.
- **Security-document look:** a guilloche seal that turns and gets an ARMED stamp, SIM cards drawn as ID cards, passport-style fields. Follows the phone's light / dark mode.
- **Meet OWO:** a little border officer in a peaked cap patrols the header. He inspects SIM cards with a magnifying glass, stamps CHECKED, keeps lookout with binoculars, radios in and dozes on the night shift. He salutes when you arm Sentinel, and in lost mode a red light flashes on his cap. Tap him to say hi, or pick him up and drop him.
- **A short tour** on first open, plus occasional "did you know?" tips.
- **Updates itself** when a new version is out. On free Wi-Fi it downloads the update in the background, so installing is one tap.

## Set up

1. Download from **[Releases](../../releases)**. Android 11+.
2. Tap the red banner and allow everything (location: **Allow all the time**), and keep the phone's **Location on**.
3. Type your **trusted number** (a friend's phone, or your second phone) and a **PIN**, tap **Save**, then **Arm**.
4. Under **Find my phone**, tap **Locking** and allow it (needed for OWO LOCK, auto-lock and the thief photo), and set a screen lock on the phone.
5. **Send a test alert** to check it reaches you.

That's all: a computer is not needed. It's an optional extra (see below).

TECNO / Infinix / itel (HiOS): switch off **Background power saving** in Settings, or checks may wait until the screen is woken.

## Watch from a computer (optional)

Nothing to install, and it works on Windows, Mac, Linux or even another phone:

1. In the app: **Particulars → Computer → Make my link**, then **Share the link** to yourself (WhatsApp, email…).
2. Open the link on your computer. It's the [Watch page](https://starscientist7.github.io/owo/watch/). Keep that tab open, and tap **Turn on alarm sound**.
3. In the app, tap **Send a test alert**. It should appear on the page within seconds.

Reports are encrypted on the phone (AES-256-GCM), travel through ntfy.sh as scrambled text, and are only unscrambled in your browser. The key is in the part of the link after `#`, which browsers never send to any server. Keep the link private. If it leaks, tap **Make a new link**.

## Use it responsibly

Only use OWO Sentinel on your own phone. It sends the phone's location to the number you choose.

## Privacy

Your trusted number, PIN, SIM details and thief photos stay on your phone. Alert reports are end-to-end encrypted, so only your own browser (or paired laptop) can read them. No account, no ads, no location tracking.

So the developer can see how many phones use OWO Sentinel (right now, and ever), the app sends a few **anonymous** numbers to the OWO stats server (Google Firebase):

- a random ID made on first launch (not linked to your name, number, Google account or phone serial)
- once a day: the app version, your country (from the mobile network or SIM, not GPS), phone model, Android version, how many times you opened the app, and how many alerts it sent that day
- while the app is on screen: a tiny "I'm here" ping every 3 seconds, so the live count stays accurate (about 2 MB per hour of screen time; nothing when the app is closed)

Only the developer can read these numbers.

## Support OWO ♥

OWO apps are free, with no ads, made by one person. If one of them made your day easier, a small tip helps keep them coming.

A worldwide tip jar is on its way ☕ Until then, the kindest tip is free: share OWO with a friend.

## Licence

Code: [GPL-3.0](LICENSE). Fonts: IBM Plex Serif and Plex Mono (SIL Open Font Licence 1.1, see `app/src/main/assets/fonts/OFL.txt`).
