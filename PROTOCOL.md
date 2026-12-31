# D300 Plus Bluetooth protocol

Worked out for interoperability from the behaviour of the official Android app, version 2.4. Unofficial and incomplete.

**Bluetooth LE:** service `FFF0`, notifications on `FFF1`, writes on `FFF2`. The device name starts with `D300`.

## Frame

| Byte | Meaning |
|---|---|
| 0 | `A5` |
| 1 | `11` to the charger, `20` from the charger |
| 2 | `20` to the charger |
| 3 | data length + 1 |
| 4 | command |
| 5… | data |
| last 2 | sum of all bytes from byte 1 to the end of the data, little endian |

Every `A5` after the first byte is sent twice. All numbers are little endian.

## Commands

| Command | Data | Reply |
|---|---|---|
| `40` hello | ASCII `GREPOW` | byte 5 = 1 when accepted. Send this first |
| `42` info | none | bytes 10 to 12 = firmware version, byte 13 = channel count |
| `43` status | channel (0 or 1) | see below |
| `44` start | 30 bytes, see below | byte 5 = 0 or an error code |
| `45` stop | none, **no channel** | byte 5 = 0 or an error code, byte 6 = channel |

## Start data

| Offset | Size | Meaning |
|---|---|---|
| 0 | 1 | channel |
| 1 | 1 | 0 charge, 1 discharge, 2 storage, 3 balance |
| 2 | 1 | 0 LiHV, 1 LiPo, 2 Li-ion, 3 LiFe |
| 3 | 1 | connection, copied from the status reply |
| 4 | 4 | target voltage per cell, mV |
| 8 | 4 | current, mA |
| 12 | 17 | zeros for charge, storage and discharge |
| 29 | 1 | cell count |

## Status reply (offsets in the whole frame)

| Offset | Size | Meaning |
|---|---|---|
| 5 | 1 | channel |
| 6 | 1 | state: 0 idle, 1 charging, 3 complete, 4 discharging, 5 discharge complete, 6 and 7 storage, 8 storage complete |
| 7 | 2 | input voltage, mV |
| 9 | 1 | battery type |
| 10 | 1 | cell count |
| 11 | 1 | temperature, °C |
| 12 | 1 | percent |
| 13, 14, 15 | 1 each | hours, minutes, seconds |
| 16 | 1 | error code |
| 17 | 1 | connection: 0 = main and balance plugs |
| 20 | 2 | output power, W, signed (negative while discharging) |
| 22 | 2 | output voltage, mV |
| 24 | 2 | target voltage per cell, mV |
| 26 | 4 | target current, mA |
| 32 | 4 | capacity, mAh |
| 36 | 4 | actual current, mA |
| 47 | 2 × 6 | cell voltages, mV |
| 59 | 2 × 6 | cell resistance, 0.1 mΩ (`FFFF` = not measured) |

Error codes are listed in `lang.js` (`e1` to `e68`).
