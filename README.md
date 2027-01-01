<h1 align="center">ChargeDeck</h1>

<p align="center">An unofficial Android app for the <b>Gens Ace iMars D300 Plus</b> charger: both channels on one screen. Stick a simple NFC tag on any battery, and it remembers that battery.</p>

<p align="center"><a href="https://github.com/yizhaq/ChargeDeck/releases/latest/download/ChargeDeck.apk"><b>⬇️ Download for Android (beta)</b></a></p>

<p align="center"><a href="https://github.com/yizhaq/ChargeDeck/releases"><img alt="Total downloads" src="https://img.shields.io/github/downloads/yizhaq/ChargeDeck/total?label=downloads"></a></p>

![ChargeDeck](images/banner.png)

> **Beta.** Tested by hand on one D300 Plus with firmware 2.0.13. Other firmware versions are untested, and other chargers are not supported. Automatic reconnect and running with the screen off are new and still being tested. Battery tags, charge history and the charge that starts after touching a tag have been tried with a real tag, phone and charger.

## Why

The official app does not store the battery you picked. Every time its charge screen opens, it takes the battery type from whatever the charger reports. On my charger that was LiFe, while I was charging LiPo. ChargeDeck keeps your batteries and checks what the charger is really doing.

## Features

- **Presets:** name, type, cell count, capacity, charge current and discharge current. Only the ones that fit the connected battery are offered
- **No preset:** charge a battery once by choosing its type and capacity. Nothing is saved
- **Starts clean:** unplug a battery, reconnect or reopen the app, and the channel asks for a preset again, so a new battery is not charged with the previous one's settings. A charge that is still running keeps its name
- **NFC tags:** stick a tag on a battery and hold the phone to it. Choose the channel, and the charge starts if the cell count and voltages fit. If they do not, it tells you and starts nothing
- **History for batteries with a tag:** each charge is saved with its capacity, time and the resistance of every cell, so a cell that is getting weaker shows up early
- **My batteries:** a list of every battery with a tag, with its history, a warning when a cell is getting weaker, and a way to rename or delete it: touch a battery, tap the pencil and give it the number you wrote on it. Works without the charger
- **Live graph** of cell voltages and current while charging: tap **Graph**
- **Backup** to a file, and a table for Excel
- **Both channels on one screen**, no scrolling
- **Every cell:** voltage and internal resistance. Tap or swipe the cells to switch between them; the table shows both
- **Checks before starting:** it will not start if the cell count or cell voltages do not match the preset you chose
- **Checks after starting:** if the charger reports a different type, voltage or cell count, the app sends a stop command and warns you
- **Reconnects by itself** when the Bluetooth link drops
- **Runs with the screen off** while charging, with a notification when a channel finishes or reports an error
- **Charge, storage and discharge** for LiPo, LiHV, Li-ion and LiFe
- **Five displays** to choose from: small batteries, big numbers, one battery, a table, or a layout like the charger's own screen
- **Buttons that show what is happening:** Charge becomes Stop only after the charger confirms it started. The motion turns off if your phone is set to remove animations
- **7 languages:** English, Hebrew, Russian, Arabic, Chinese, French and Spanish
- **No account, and your data stays on the phone.** The internet is used for one thing: looking for a new version on this GitHub page and downloading it. Nothing about you or your batteries is sent, and the daily check can be switched off
- **Updates inside the app:** when a new version is released here, a line appears at the top. Tap **Update**. It is never offered while a battery is charging

## Screenshots

Taken from the app with demo data.

![Screens](images/screens.png)

The five displays:

![Displays](images/views.png)

## Install

1. Download [`ChargeDeck.apk`](https://github.com/yizhaq/ChargeDeck/releases/latest/download/ChargeDeck.apk) on an Android phone (Android 7 or newer).
2. Open it and allow installing from this source when Android asks.
3. Close the Gens Ace app completely. Only one app should be connected to the charger.
4. Open ChargeDeck, tap **Connect** and choose your charger.
5. Tap **Choose preset** and add your battery.

Want to look around first? Tap the **ChargeDeck** title and choose **Demo without a charger**.

**On a computer:** download [`ChargeDeck.html`](https://github.com/yizhaq/ChargeDeck/releases/latest/download/ChargeDeck.html) and open it in Chrome or Edge on a computer with Bluetooth. This version has had less testing.

## Battery tags and history

1. Open the app and hold a new tag to the back of the phone. Choose the preset it belongs to, then hold the tag again to write it. Do this once per battery.
2. From then on: plug the battery in, including the balance plug, and hold the phone to its tag. The phone must be unlocked; the app does not have to be open.
3. Choose channel A or B. **The charge starts right away** at the preset's current, which is shown before you choose. Tap **Do not charge** first if you only want the history, storage or discharge.

It still asks for confirmation for LiHV, or when the cells differ by more than 100 mV.

The app sees only the cell count and voltages, not the capacity. If you touch the tag of a 6S 7000 and connect a 6S 2200, it cannot tell, and will charge at the current for the 7000. Check the current.

You can also touch the tag during or right after a charge; that charge is still saved to the battery. Moving a tag to another battery starts its history from zero.

The battery button at the top lists all your tagged batteries. While the list is open, touching a tag only opens that battery's history; it never starts a charge. This is how you tell two identical batteries apart.

The tag holds the battery's name and settings. The history stays in the phone, in the app's own storage, so save a backup file now and then. Ordinary NTAG213 tags are enough. Battery wraps contain aluminium, which blocks ordinary tags: use on-metal tags, or stick the tag on the strap or the lead.

## Good to know

- The stop command in the charger's protocol does not name a channel. ChargeDeck checks both channels after every stop and tells you if the other one stopped too.
- When a channel finishes, tap **Done** to release it. The readings stay on screen until you do.
- Discharge stops at 3.60 V per cell for LiPo. The charger can only discharge 15 W per channel, so a 6S pack discharges at about 0.6 A and takes hours. The charger gets hot while discharging: keep its vents clear.
- Resistance appears only after the charger has measured it. A full battery may finish before that.
- There is no firmware update in this app, on purpose.
- If the phone disconnects, the charger is expected to keep going with the settings it already received.

## Reporting problems

Tap the **ChargeDeck** title, then **Share log**. Open an issue with the log, your phone model, the charger firmware shown at the top of the app, and what you did before it happened.

## Safety

LiPo batteries can catch fire. Check the type, cell count and current before every charge, do not leave charging batteries unattended, and charge on a surface that does not burn. If anything looks wrong, stop on the charger itself. Use this app at your own risk.

## For developers

- [PROTOCOL.md](PROTOCOL.md) describes the Bluetooth protocol
- `app.html` is the interface and safety logic, `proto.js` the frames, `lang.js` the texts, `src/` the Android Bluetooth layer
- `bash build.sh` builds the app on Ubuntu. The packages it needs are listed at the top of the file
- Tests: `node test/t.js` for the protocol; `node test/ui.js`, `node test/link.js`, `node test/fit.js`, `node test/anim.js` and `node test/hist.js` run the interface against a simulated charger (they need Playwright)

Translation fixes are welcome, they are all in `lang.js`.

Unofficial community project, not affiliated with Gens Ace or Grepow. Gens Ace and iMars are trademarks of their owners.
