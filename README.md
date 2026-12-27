<p align="center">
  <img src="screenshots/logo.png" alt="FluxRate Logo" width="120"/>
</p>

<h1 align="center">FluxRate</h1>
<p align="center">
  A currency converter for Android that also works without a connection.
</p>
<p align="center">
  About 170 currencies, more than 120 coins, gold and silver. No ads, no tracking, no account.
</p>

---

## Screenshots

<p align="center">
  <img src="screenshots/dark.png" alt="Converting dollars to rupees, dark theme" width="250"/>
  &nbsp;&nbsp;
  <img src="screenshots/light.png" alt="Converting gold to rupees, light theme" width="250"/>
  &nbsp;&nbsp;
  <img src="screenshots/selector.png" alt="Choosing a currency, with the last used ones at the top" width="250"/>
</p>

## What it does

- **Converts while you type,** on its own number pad. Hold the delete key to start again from 0.
- **Works offline.** The last rates stay on the phone, and the screen always says which day they are from.
- **New rates every day** from [fawazahmed0/exchange-api](https://github.com/fawazahmed0/exchange-api). They are daily rates, not live market prices.
- **Finds a currency by name, code or country:** "Germany" gives the euro, "Scotland" the pound. What you used last is at the top.
- **Copies the result** when you tap it, as a plain number that a calculator or a spreadsheet understands.
- **Swaps the two currencies** with one tap, and remembers the pair and the amount for next time.
- **Shows big and tiny amounts in full.** One rupee in bitcoin is about 0.0000002, not 0.
- **Weighs gold and silver** in troy ounces, grams or kilograms.
- **Groups digits** the international way (1,234,567) or the Indian way (12,34,567).
- **Light and dark theme,** upright and sideways, with large text and with TalkBack labels.

The only permission it asks for is internet access, to get the rates.

## Tech Stack

| Layer | Technology |
|-------|-----------|
| UI | Jetpack Compose, Material 3 |
| Architecture | MVVM (ViewModel + StateFlow) |
| Networking | Retrofit 2 + Moshi |
| Caching | SharedPreferences + Moshi serialization |
| Styling | Custom theme with Space Grotesk typography |
| Min SDK | 24 (Android 7.0) |
| Target SDK | 36 |

## API

FluxRate uses the **[fawazahmed0/exchange-api](https://github.com/fawazahmed0/exchange-api)** — a free, open-source feed of currencies, coins and metals that is updated once a day.

- **Primary endpoint:** `https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/`
- **Fallback endpoint:** `https://latest.currency-api.pages.dev/v1/`

The app gets the rates for one US dollar and the names of the currencies, and works out everything else on the phone. Which country uses which currency comes from Android itself.

## Project Structure

```
app/src/main/java/com/oss/fluxrate/
├── data/
│   ├── network/        # Retrofit API interfaces & NetworkModule
│   └── repository/     # RateRepository (fetch, cache, fallback)
├── domain/             # Converting, rounding, typing and searching (unit tested)
├── ui/
│   ├── screens/        # Converter, currency picker, settings, splash
│   ├── theme/          # Colors, Typography, Theme
│   └── util/           # FlagMapper (flags and coin logos)
├── FluxRateApplication.kt
└── MainActivity.kt
```

## Building

```bash
# Debug build
./gradlew assembleDebug

# Tests
./gradlew testDebugUnitTest

# Release build (signed only if signing details are set, see below)
./gradlew assembleRelease
```

### Release signing

Debug builds need no setup. To sign a release build, copy `keystore.properties.example` to `keystore.properties` and fill in your own keystore path, alias and passwords. That file is ignored by Git, so it stays on your machine.

You can also set these environment variables, for example in CI: `FLUXRATE_STORE_FILE`, `FLUXRATE_STORE_PASSWORD`, `FLUXRATE_KEY_ALIAS` and `FLUXRATE_KEY_PASSWORD`. Without either, the release APK is built unsigned.

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
