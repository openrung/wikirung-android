<div align="center">

<img src=".github/wikirung.svg" width="128" alt="WikiRung app icon">

# WikiRung for Android

**The Wikipedia app, minimally modified to add the [OpenRung SDK](https://github.com/openrung/openrung-sdk).**

[![Download APK](https://img.shields.io/badge/Download-APK-1D8A4F?logo=android&logoColor=white)](https://github.com/openrung/wikirung-android/releases/latest)
[![OpenRung SDK 0.3.3](https://img.shields.io/badge/OpenRung%20SDK-0.3.3-1D8A4F)](https://github.com/openrung/openrung-sdk)
[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](COPYING)

[WikiRung for iOS](https://github.com/openrung/wikirung-ios) · [TeleRung for Android](https://github.com/openrung/telerung-android) · [TeleRung for iOS](https://github.com/openrung/telerung-ios)

</div>

---

WikiRung is a minimally modified Wikipedia client whose only addition is the
OpenRung SDK. It shows what the SDK does in a real app: Wikipedia loads directly
while it can, and when the direct connection fails, the SDK carries it through
an OpenRung relay. No VPN, no extra permission, nothing else on the device changes.

```mermaid
flowchart LR
    app["WikiRung"] -- "direct" --> wiki["Wikipedia"]
    app -. "if direct fails" .-> relay["OpenRung relay"] -.-> wiki
```

## The integration

One line on the app's shared OkHttp client does the work:

```kotlin
OkHttpClient.Builder()
    // ...the app's existing configuration...
    .openRung()
```

| File | Change |
| --- | --- |
| [`OkHttpConnectionFactory.kt`](app/src/main/java/org/wikipedia/dataclient/okhttp/OkHttpConnectionFactory.kt) | `.openRung()` on the shared client. |
| [`OpenRungPoc.kt`](app/src/main/java/org/wikipedia/OpenRungPoc.kt), [`WikipediaApp.kt`](app/src/main/java/org/wikipedia/WikipediaApp.kt) | Starts the SDK for `wikipedia.org`, `wikimedia.org` and their subdomains. |
| [`app/libs/`](app/libs) | The SDK's Android library. |

Everything else is what an unofficial fork needs: its own name, icon and package
(`org.openrung.wikirung`), and no usage reports. [Full list of changes](OPENRUNG.md).

## Get it

- **Download:** [`WikiRung-arm64.apk`](https://github.com/openrung/wikirung-android/releases/latest)
  for arm64 phones. Check it against the `.sha256` file next to it.
- **Build:** `./gradlew :app:assembleWikirungRelease`

> [!NOTE]
> WikiRung is not made, endorsed or supported by the Wikimedia Foundation.
> Wikipedia is a trademark of the Wikimedia Foundation. Read
> [what the SDK sends](https://github.com/openrung/openrung-sdk#what-the-sdk-sends)
> before you use it.

## License

Apache-2.0, like the [Wikipedia app](https://github.com/wikimedia/apps-android-wikipedia)
it is based on. The OpenRung SDK is MPL-2.0 and carries its own
[third-party notices](https://github.com/openrung/openrung-sdk/blob/main/THIRD_PARTY_NOTICES.md).
