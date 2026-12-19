# Smartuse for Android

[한국어](README.md) · English · [Smartuse for iPhone](https://github.com/SongJunX/smartuse-iphone)

Speak or type to find controls and review one action at a time in an Android app. Practice works without an account, an AI server or Accessibility access. Android 10 or newer is required.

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

## Try it

1. In **Practice**, press **Tap Music** and **Find Lights**. These cards only affect the practice room.
2. For a real session, choose **App control**, read the disclosure, and enable Smartuse in Android Accessibility if you agree. If Android restricts the setting, read [Google’s guidance](https://support.google.com/android/answer/12623953?hl=en) first.
3. Return to Smartuse, tap **Agree and choose an app**, and select a non-sensitive app. Tap the floating waveform to open the panel or drag it out of the way.
4. Type a command or tap **Speak** to dictate. Tap **Review**. Local find requests show the item immediately. For other actions, check the details and tap **Run**.
5. Tap **End** or hold the waveform to stop. **Hide** cancels the current request and returns to the waveform. A session ends after five minutes, when the screen turns off, or when the device locks. Disable the Accessibility permission separately in Android Settings.

| English | 한국어 | Effect |
| --- | --- | --- |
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

In **App control → Connect AI**, enter `http://127.0.0.1:8787` and the generated Smartuse token. Other addresses require HTTPS. Select an app, type a goal and tap **Ask AI**. Review the server address and the exact items before pressing **Send**. A separate **Run** approval is required before an action. Close the server when finished, remove the port forwarding with `adb reverse --remove tcp:8787` and unset the environment variables.

For a local integration test without an API key, run `node docs/fixture/mock.mjs` with a fresh Smartuse token. The [test fixture](docs/fixture/Board.java) is an independent app for checking taps and text input. Build it after the main APK with `bash docs/fixture/build.sh`, then install `docs/fixture/build/Board.apk` on your test emulator. Choose **A Board** in Smartuse and try `tap Coffee`. To test the mock, enter `coffee` and use **Ask AI**.

## Privacy and limits

Accessibility is a powerful permission. Use a test device and stay present. Local commands read accessible labels on demand and do not make a Smartuse server request. Only approved AI requests share the instruction, Android platform identifier and up to 60 item IDs, labels and editable flags with your server and its model provider. Labels can contain private information. A request already sent cannot be recalled.

The app does not record the screen, save command histories or persist the server token to disk. Filtering of sensitive labels and fields is incomplete. Keep payment, authentication, private conversations and irreversible actions outside Smartuse. Apps without useful accessibility information may not work. System dialogs and third-party app labels can follow their own language settings.

Independent community software inspired by [Skydive](https://openai.com/index/meet-skydive/). No affiliation with OpenAI, Google or Meta. Review the [Google Play Accessibility API policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en) before considering store distribution.

[MIT license](LICENSE) · [Gradle Wrapper license](gradle/wrapper/LICENSE)
