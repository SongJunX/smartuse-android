# Smartuse for Android

[한국어](README.md) · English · [Smartuse for iPhone](https://github.com/SongJunX/smartuse-iphone)

[0.3.0 debug APK for testing](https://github.com/SongJunX/smartuse-android/releases/tag/v0.3.0) · [Blocked action](docs/blocked.png)

Move a blue pointer over a selected app using a floating trackpad. **Drag to move. Tap once to click at the arrow tip.** You can also say “Move to Search” or type a command. The pointer runs locally on Android 10+ with no server or account.

<p align="center">
  <img src="docs/live.png" width="32%" alt="실시간 포인터 설정 · Live pointer setup">
  <img src="docs/drag.png" width="32%" alt="터치패드로 이동한 화살표 · Moved pointer, Count 0">
  <img src="docs/pointer.png" width="32%" alt="별도 앱에서 실제로 클릭한 결과 · A Board, Count 1">
</p>

These screens show the Korean interface on Android 15. The [separate test app](docs/fixture/Board.java) registers an actual Coffee button press, changing Count 0 to Count 1.

## Start a session

1. Read the **Live pointer** disclosure. If you agree, tap **Agree, choose app and enable**. Select a non-sensitive app.
2. Enable Smartuse in Android Accessibility within two minutes. The app you chose opens with a pointer and pad. If the time elapsed or access is already enabled, return to Smartuse, tap **Agree and start pointer**, and choose the app. If Android restricts access, read [Google’s guidance](https://support.google.com/android/answer/12623953?hl=en).
3. Drag on the dark blue pad. Slow drags give finer control. Fast swipes travel farther. A short pad tap **clicks immediately without a second prompt**. Use **↑ / ↓** to move the panel out of the way.
4. Tap **Speak** to issue a local command or **Type** to enter one and tap **Review**. Movement and find requests take effect immediately. For clicks requested by voice or text, edits, scrolling, Back and AI suggestions, review the proposed step and tap **Run**.
5. **Hide** turns the pad into a movable waveform. Tap the waveform to restore the pad. Tap **End** or hold the waveform to stop. A session ends after five minutes, when the screen turns off, or when the device locks. Disable Accessibility access separately in Android Settings.

For a trial without permissions, open **Practice** and press **Tap Music** or **Find Lights**. The practice cards only affect the practice room.

## Choose your language

Use **EN ▾** or **KO ▾** in the header to choose **System default**, **한국어** or **English**. The default follows the device language preferences, falling back to English. Android 13 and later sync this choice with [Android’s app language settings](https://developer.android.com/guide/topics/resources/app-languages). Earlier releases store just the language preference locally.

- The interface, practice room, action previews, error messages and safety warnings follow your selection.
- Voice input requests Korean (Korea) or English (US). Smartuse tries on-device recognition on supported Android 12+ devices. If unavailable, a separate choice lets you use system recognition, which may send audio to a provider. You can always type.
- Typed commands accept both languages. In practice, `Tap Music` and `음악 눌러줘` toggle the same card. In other apps, use the **actual on-screen label**. For example, `Tap 검색` works when the button says 검색. AI responses are requested in the language of the instruction.

## Build and run

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK directory or open this project in Android Studio.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is for testing. Use your own application ID, version scheme and signing credentials for distribution. Never commit keys or tokens.

## Commands

| English | 한국어 | Effect |
| --- | --- | --- |
| Move to Search | 검색으로 이동 | Put the pointer on a matching label. |
| Move left 30 | 왼쪽 30 | Move left by 30dp. The default is 48dp. |
| Center | 가운데 | Move to the center of the screen. |
| Click here | 여기 클릭 | Review a single touch at the current tip. |
| Find Search | 검색 찾아줘 | Briefly outline a matching item. |
| Tap Maps | 지도 눌러줘 | Propose a click on a matching button. |
| Type Seoul Forest | 서울숲 입력 | **Replace all text** in the input field you selected. |
| Scroll down / Scroll up | 아래로 / 위로 | Scroll the main scrollable area. |
| Go back | 뒤로 | Request Android Back. |
| Stop | 멈춰 | End the current control session. |

## Optional AI suggestions

The bundled single-user server requires Node.js 22+ and a separate OpenAI API key. API fees may apply. Set `OPENAI_API_KEY` securely in the server environment. Use only the **Smartuse token** in the app.

```sh
node --test server/server.test.mjs
export SMARTUSE_TOKEN="$(openssl rand -hex 24)"
# For a connected development device or emulator
adb reverse tcp:8787 tcp:8787
node server/server.mjs
```

In **Live pointer → Connect AI**, enter `http://127.0.0.1:8787` and the generated Smartuse token. Other addresses require HTTPS. Select an app, tap **Type**, enter a goal and tap **Ask AI**. Review the server address and the exact items before pressing **Send**. A separate **Run** approval is required before an action. Close the server when finished, remove the port forwarding with `adb reverse --remove tcp:8787` and unset the environment variables.

For a local integration test without an API key, run `node docs/fixture/mock.mjs` with a fresh Smartuse token. The [test fixture](docs/fixture/Board.java) is an independent app for checking taps and text input. Build it after the main APK with `bash docs/fixture/build.sh`, then install `docs/fixture/build/Board.apk` on your test emulator. Choose **A Board** in Smartuse and try `tap Coffee`. To test the mock, enter `coffee` and use **Ask AI**.

## How it works

The pointer is a non-interactive Android accessibility overlay. Dragging it requires no screen inspection or network calls. Tapping the pad checks the active app, bounds, visible windows and sensitive controls, then sends a touch using Android’s [dispatchGesture](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#dispatchGesture(android.accessibilityservice.GestureDescription,android.accessibilityservice.AccessibilityService.GestureResultCallback,android.os.Handler)). Hardware mouse hover, secondary clicks and drag-and-drop are unsupported. Named taps use accessibility actions. Apps with custom-drawn controls may not expose usable labels.

## Privacy and limits

Accessibility is a powerful permission. Use a test device and stay present. Local commands read accessible labels on demand and do not make a Smartuse server request. Only approved AI requests share the instruction, Android platform identifier and up to 60 item IDs, labels and editable flags with your server and its model provider. Labels can contain private information. A request already sent cannot be recalled.

The app does not record the screen, save command histories or persist the server token to disk. Filtering of sensitive labels and fields is incomplete. Keep payment, authentication, private conversations and irreversible actions outside Smartuse. Apps without useful accessibility information may not work. System dialogs and third-party app labels can follow their own language settings.

Independent community software inspired by [Skydive](https://openai.com/index/meet-skydive/). No affiliation with OpenAI, Google or Meta. Review the [Google Play Accessibility API policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en) before considering store distribution.

[MIT license](LICENSE) · [Gradle Wrapper license](gradle/wrapper/LICENSE)

## About the developer

[Jun Song](https://sjtech.ai/jun-song) develops Smartuse for Android. He also works on local AI at [SJTech](https://sjtech.ai/data-center-hardware), which supplies GPU servers and AI workstations. He shares hardware tests and model releases on X as [@songjun](https://x.com/songjun).
