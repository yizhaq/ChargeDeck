<h1 align="center">ChargeDeck</h1>

<p align="center">An unofficial Android app for the <b>Gens Ace iMars D300 Plus</b> charger: both channels on one screen, and it remembers your batteries.</p>

<p align="center"><a href="https://github.com/yizhaq/ChargeDeck/releases/latest/download/ChargeDeck.apk"><b>⬇️ Download for Android (beta)</b></a></p>

<p align="center"><a href="https://github.com/yizhaq/ChargeDeck/releases"><img alt="Total downloads" src="https://img.shields.io/github/downloads/yizhaq/ChargeDeck/total?label=downloads"></a></p>

![ChargeDeck](images/banner.png)

> **Beta.** Tested by hand on one D300 Plus with firmware 2.0.13. Other firmware versions are untested, and other chargers are not supported. Automatic reconnect and running with the screen off are new and still being tested.

## Why

The official app does not store the battery you picked. Every time its charge screen opens, it takes the battery type from whatever the charger reports. On my charger that was LiFe, while I was charging LiPo. ChargeDeck keeps your batteries and checks what the charger is really doing.

## Features

- **Saved batteries:** name, type, cell count, capacity, charge current and discharge current, remembered for each channel
- **Both channels on one screen**, no scrolling
- **Every cell:** voltage, estimated percentage and internal resistance
- **Checks before starting:** it will not start if the cell count or cell voltages do not match the battery you chose
- **Checks after starting:** if the charger reports a different type, voltage or cell count, the app sends a stop command and warns you
- **Reconnects by itself** when the Bluetooth link drops
- **Runs with the screen off** while charging, with a notification when a channel finishes or reports an error
- **Charge, storage and discharge** for LiPo, LiHV, Li-ion and LiFe
- **Five displays** to choose from: small batteries, big numbers, one battery, a table, or a layout like the charger's own screen
- **Buttons that show what is happening:** Charge becomes Stop only after the charger confirms it started. The motion turns off if your phone is set to remove animations
- **7 languages:** English, Hebrew, Russian, Arabic, Chinese, French and Spanish
- **No account and no internet access.** The app does not ask for the internet permission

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
5. Tap **Choose battery** and add your battery.

Want to look around first? Tap the **ChargeDeck** title and choose **Demo without a charger**.

**On a computer:** download [`ChargeDeck.html`](https://github.com/yizhaq/ChargeDeck/releases/latest/download/ChargeDeck.html) and open it in Chrome or Edge on a computer with Bluetooth. This version has had less testing.

## Good to know

- The stop command in the charger's protocol does not name a channel. ChargeDeck checks both channels after every stop and tells you if the other one stopped too.
- When a channel finishes, tap **Done** to release it. The readings stay on screen until you do.
- Discharge stops at 3.60 V per cell for LiPo. The charger can only discharge 15 W per channel, so a 6S pack discharges at about 0.6 A and takes hours. The charger gets hot while discharging: keep its vents clear.
- The cell percentage is estimated from voltage, so it reads high while charging.
- Resistance appears only after the charger has measured it.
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
- Tests: `node test/t.js` for the protocol; `node test/ui.js`, `node test/link.js`, `node test/fit.js` and `node test/anim.js` run the interface against a simulated charger (they need Playwright)

Translation fixes are welcome, they are all in `lang.js`.

Unofficial community project, not affiliated with Gens Ace or Grepow. Gens Ace and iMars are trademarks of their owners.
