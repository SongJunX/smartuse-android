# Android에서 직접 검증하기

2026년 12월 19일 기준 0.2.0 (2)에서 JVM 테스트 22개와 서버 테스트 5개를 통과했습니다. Android Lint는 문제를 보고하지 않았습니다. 서명 검증을 마친 디버그 APK에서 영어와 한국어 리소스를 확인했습니다. 아래 에뮬레이터 화면은 이전 버전에서 촬영했습니다. 이번 버전의 언어 전환 및 음성 인식은 실기기에서 추가 확인이 필요합니다.

## 자동 검사

저장소 루트에서 JDK 17과 Android SDK 35를 사용합니다. JVM 테스트는 명령 해석, 중복 대상, 입력란 검증, 민감한 항목 차단, 요청 형식, 서버 주소와 AI 응답 검증을 포함합니다.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
node --test server/server.test.mjs
```

## 두 언어 확인

JVM 테스트는 한국어와 영어 리소스 키와 형식 지정자, 양쪽 연습 예시의 실제 명령 해석, 두 언어의 민감 정보 차단, 음성 인식 언어 태그를 검사합니다. 기기에서는 다음 사항을 확인하세요.

1. 상단 **KO ▾ / EN ▾**에서 언어를 고르고 연습 카드, 오류 메시지, 접근성 안내가 함께 변경되는지 확인합니다.
2. “Tap Music”과 “음악 눌러줘”를 차례로 입력해 같은 카드가 켜졌다 꺼지는지 확인합니다.
3. 앱을 다시 열어 선택한 언어가 유지되는지 확인합니다. 시스템 기본값을 선택한 뒤 기기 언어를 바꿔 확인합니다.
4. 인식 언어가 설치된 기기에서 파형을 누르고 각 언어로 명령합니다. 실제 시스템 권한 창과 외부 인식기 화면의 언어는 Android나 해당 앱의 설정을 따를 수 있습니다.

## 다른 앱 제어 재현하기

테스트 전용 Android 에뮬레이터를 사용하세요. [A Board](fixture/Board.java)는 버튼, 입력란과 긴 목록만 있는 독립 앱입니다. 인터넷 권한이 없고 전송 버튼도 화면의 문구만 바꿉니다. 아래 셸 스크립트는 macOS와 Linux에서 Android SDK 도구와 Gradle의 기본 디버그 키로 APK를 만듭니다. 운영용 키를 사용하지 마세요.

```sh
bash docs/fixture/build.sh
adb devices
# 기기 목록에서 테스트 에뮬레이터를 지정합니다.
export ANDROID_SERIAL=emulator-5554
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r docs/fixture/build/Board.apk
```

1. Smartuse에서 **앱 제어**의 안내를 읽고 동의한 뒤 Android 설정에서 Smartuse 접근성 서비스를 켭니다. 앱 선택 목록에서 **A Board**를 선택합니다.
2. 파형을 누르고 `tap Coffee`를 입력한 뒤 **명령 확인**을 누릅니다. 아직 `Count 0`입니다. **실행**을 누르면 `Count 1`이 됩니다.
3. **Search** 입력란을 직접 누른 뒤 파형을 다시 열어 `type Hello`를 입력합니다. 대상을 확인하고 **실행**을 누르면 검색창에 `Hello`가 표시됩니다.
4. 파형을 길게 누르면 세션이 종료됩니다. 아래는 Android 15(API 35) ARM64 에뮬레이터에서 위 두 명령을 실행한 결과입니다.

<img src="fixture/result.png" alt="별도 테스트 앱이 Count 1과 Hello를 표시함" width="260">

### 서버 연결 실험

실제 API 키를 사용하지 않고 [테스트 서버](fixture/mock.mjs)로 통신과 동작 승인을 확인할 수 있습니다. 이 서버는 로컬에서만 열리고 `coffee` 요청에 정해진 한 단계만 제안합니다. 토큰은 테스트용으로 새로 만들어 기기에 입력하세요.

```sh
adb reverse tcp:8787 tcp:8787
export SMARTUSE_TOKEN="$(openssl rand -hex 24)"
printf '%s\n' "$SMARTUSE_TOKEN"
node docs/fixture/mock.mjs
```

1. **앱 제어 → AI 연결 설정**에 `http://127.0.0.1:8787`과 위 테스트 토큰을 입력합니다.
2. **A Board**를 다시 선택해 파형을 누르고 `coffee`를 입력합니다. **AI 제안**으로 전송 대상과 항목을 검토하고 **전송**을 선택합니다.
3. 제안을 받은 시점에도 카운터는 그대로입니다. **실행**을 눌러야 카운터가 한 번 올라갑니다. 이전 값을 유지한 에뮬레이터에서는 `Count 1`에서 `Count 2`로 바뀌는 것을 확인했습니다. 실제 모델의 정확도는 이 검사에 포함되지 않습니다.
4. 세션을 끝낸 뒤 서버에서 Ctrl+C를 누르고 `adb reverse --remove tcp:8787`을 실행합니다. 테스트 앱은 `adb uninstall local.automation.board`로 제거할 수 있습니다.

### 추가 수동 확인 항목

- `tap Send`는 차단되어야 합니다. `find Coffee`는 카운터를 바꾸지 않고 위치만 표시해야 합니다.
- 승인 화면에서 목록을 직접 옮기거나 다른 앱으로 바꾼 다음 실행해도 기존 대상을 누르지 않아야 합니다.
- 음성 인식이 없는 에뮬레이터에서는 글로 입력하세요. 실제 음성 인식, 기기별 키보드 동작과 접근성 제약은 실기기에서 별도 확인이 필요합니다.
