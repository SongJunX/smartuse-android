# Smartuse for Android

한국어 · [English](README.en.md) · [Smartuse for iPhone](https://github.com/SongJunX/smartuse-iphone)

[0.3.0 테스트용 APK](https://github.com/SongJunX/smartuse-android/releases/tag/v0.3.0) · [민감한 버튼 차단 화면](docs/blocked.png)

선택한 앱 위에 **파란 마우스 포인터와 터치패드**가 나타납니다. 패드를 밀어 화살표를 움직이고 짧게 한 번 눌러 화살표 끝을 클릭하세요. “검색으로 이동”이라고 말해 버튼을 찾을 수도 있습니다. Android 10 이상에서 동작하며 포인터에 인터넷이나 AI 계정은 필요 없습니다.

<p align="center">
  <img src="docs/live.png" width="32%" alt="실시간 포인터 설정 · Live pointer setup">
  <img src="docs/drag.png" width="32%" alt="터치패드로 이동한 화살표 · Moved pointer, Count 0">
  <img src="docs/pointer.png" width="32%" alt="별도 앱에서 실제로 클릭한 결과 · A Board, Count 1">
</p>

Android 15 에뮬레이터에서 별도 테스트 앱 [A Board](docs/fixture/Board.java)를 연 모습입니다. 패드에서 손가락을 떼면 화살표만 이동하고, 짧게 한 번 더 누르면 **Coffee** 버튼의 카운터가 0에서 1로 바뀝니다. [직접 재현하기](docs/TESTING.md)

## 포인터 시작하기

1. 첫 화면 **실시간 포인터**에서 권한 안내를 읽고, 동의한다면 **동의하고 앱 선택 후 권한 켜기**를 누르세요. 민감한 정보가 없는 앱 하나를 선택하세요.
2. 열린 Android 접근성 설정에서 2분 안에 Smartuse를 켜면 선택한 앱이 열리고 포인터가 표시됩니다. 시간이 지났거나 권한이 이미 켜져 있다면 Smartuse에서 **동의하고 포인터 시작**을 누르고 앱을 고르세요. 설정이 제한된 경우 [Google의 안내](https://support.google.com/android/answer/12623953?hl=ko)를 읽어 보세요.
3. **짙은 파란색 패드** 위에서 천천히 밀면 정밀하게, 빠르게 밀면 멀리 이동합니다. 한 번 짧게 누르면 **별도 확인 없이 즉시 터치**합니다. 패드가 목표를 가리면 **↑ / ↓**로 옮기세요.
4. **음성 입력**은 말한 명령을 바로 해석합니다. **글 입력**에서는 명령을 적은 뒤 **명령 확인**을 누르세요. 위치 이동과 찾기는 바로 표시됩니다. 음성·글·AI로 요청한 클릭, 글 교체, 스크롤, 뒤로 가기는 **실행**을 눌러야 합니다.
5. **접기**를 누르면 패드가 이동 가능한 파형으로 바뀝니다. 파형을 한 번 누르면 패드로 돌아옵니다. **종료**를 누르거나 파형을 길게 눌러 멈추세요. 세션은 최대 5분이며 화면이 꺼지거나 기기가 잠기면 종료됩니다. Android 접근성 권한 자체는 설정에서 끌 수 있습니다.

권한 없이 써 보려면 **연습하기**에서 **음악 눌러줘**와 **조명 찾아줘**를 눌러 보세요. 이 카드는 연습 공간 안에서만 작동합니다.

## 언어 설정

처음에는 기기의 언어를 따르고, 지원하는 언어가 없으면 영어로 표시됩니다. 상단 **KO ▾ / EN ▾**를 눌러 **시스템 기본값**, **한국어**, **English** 중에서 고르세요. Android 13 이상에서는 [Android 앱별 언어 설정](https://developer.android.com/guide/topics/resources/app-languages?hl=ko)과 연동됩니다. Android 10~12에서는 기기에 언어 선택만 저장합니다.

- 음성 인식은 선택한 언어에 맞춰 한국어(한국) 또는 영어(미국)를 요청합니다. 해당 언어의 음성 모델이 설치되어 있어야 기기 내 인식이 가능합니다.
- 글로 쓰는 명령은 두 언어 모두 인식합니다. **연습하기**에서 “음악 눌러줘”와 “Tap Music”은 같은 카드를 바꿉니다. 다른 앱의 버튼 이름은 실제 화면에 적힌 그대로 말해 주세요. 예를 들어 한국어 앱에서는 “Tap 검색”도 쓸 수 있습니다.
- 동작 승인과 차단 안내는 선택한 언어로 표시합니다. AI 답변은 요청 문장의 언어를 따르도록 설정했습니다.

[설계 비교](docs/RESEARCH.ko.md) · [데이터 처리와 한계](SECURITY.md) · [AI 서버](server/README.md) · [검증 가이드](docs/TESTING.md)

## 직접 실행하기

JDK 17, Android SDK Platform 35, Build Tools 35.0.0이 필요합니다. Android Studio에서 이 디렉터리를 열거나 SDK 위치를 `ANDROID_HOME`으로 지정한 뒤 실행하세요. Gradle Wrapper가 최초 실행 시 빌드 도구와 의존성을 내려받습니다.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

디버그 APK는 개발 및 테스트용입니다. 공개 배포 전에는 본인 소유의 앱 ID, 별도 서명 키와 버전 체계를 준비하세요. 키와 토큰을 저장소에 커밋하지 마세요.

## 명령 예시

| 요청 | 동작 |
| --- | --- |
| `검색으로 이동` 또는 `Move to Search` | 화면의 항목을 찾아 화살표 끝을 해당 위치에 놓습니다. |
| `왼쪽 30` 또는 `Move left 30` | 왼쪽으로 30dp 이동합니다. 숫자를 생략하면 48dp입니다. |
| `가운데` 또는 `Center` | 화면 가운데로 이동합니다. |
| `여기 클릭` 또는 `Click here` | 현재 포인터 위치를 확인한 뒤 한 번 터치합니다. |
| `검색 찾아줘` 또는 `find Search` | 보이는 항목에 파란 테두리를 잠시 표시합니다. |
| `지도 눌러줘` 또는 `tap Maps` | 접근성 트리에서 이름이 일치하는 클릭 가능한 항목을 제안합니다. |
| `서울숲 입력` 또는 `type Seoul Forest` | **선택한 입력란 전체를 교체**합니다. 먼저 해당 입력란을 직접 누르세요. |
| `아래로`, `위로`, `뒤로` | 스크롤 또는 Android 뒤로 가기를 제안합니다. |
| `멈춰` 또는 `stop` | 현재 제어 세션을 끝냅니다. 항상 듣는 기능은 없습니다. |

음성 인식은 Android 12 이상에서 지원되는 기기 내 인식기를 우선 사용합니다. 이용할 수 없으면 안내를 읽고 시스템 음성 인식을 선택할 수 있습니다. 제공업체에서 음성을 처리할 수 있습니다. 음성 인식기가 없는 기기에서도 글로 입력할 수 있습니다.

## 선택 기능 · 자연어로 다음 단계 제안받기

예를 들어 “지금 화면에서 타이머를 설정하려면 어디를 눌러야 해?”라고 물을 수 있습니다. [서버 안내](server/README.md)를 따라 Node.js 22 이상에서 `SMARTUSE_TOKEN`과 `OPENAI_API_KEY`를 서버에 설정하세요. 기기에는 **Smartuse 서버 토큰만** 입력합니다. 모델 사용료가 발생할 수 있습니다.

```sh
node server/server.mjs
# 개발 기기에서만, USB 연결 또는 에뮬레이터
adb reverse tcp:8787 tcp:8787
```

1. **실시간 포인터 → AI 연결 설정**에서 서버 기본 주소와 토큰을 넣고 적용하세요. 위 개발 환경의 주소는 `http://127.0.0.1:8787`입니다. 그 외 주소는 HTTPS만 지원합니다.
2. 앱을 고른 뒤 패드의 **글 입력**을 누르고 목표를 입력하세요. **AI 제안**을 누르면 전송할 서버 주소, 요청과 화면 항목 목록이 표시됩니다. 개인정보가 보이면 취소하세요.
3. **전송**을 누르면 한 번만 제안을 요청합니다. 제안이 동작인 경우 **실행**을 별도로 눌러야 합니다. 자동으로 다음 단계를 반복하지 않습니다.

## 구현과 범위

- `MainActivity`, `ListenActivity`가 연습 공간과 권한 안내, 음성 입력을 담당합니다.
- `GuideService`, `Controls`가 한 앱으로 제한한 세션, 이동식 제어창, 만료와 취소를 관리합니다. 앱 선택 없이 접근성 권한만 켜거나 재부팅하면 세션을 시작하지 않습니다.
- `Trackpad`, `PointerMotion`, `PointerView`가 움직임을 처리합니다. 이동 중에는 접근성 트리를 읽지 않습니다. 화살표는 터치를 가로채지 않는 접근성 오버레이입니다. 클릭할 때 창과 위치를 검사하고 Android [dispatchGesture](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#dispatchGesture(android.accessibilityservice.GestureDescription,android.accessibilityservice.AccessibilityService.GestureResultCallback,android.os.Handler))로 실제 터치를 보냅니다. 하드웨어 마우스의 호버, 우클릭, 끌어서 놓기는 지원하지 않습니다.
- `Screen`이 화면 요소를 수집하고 실행 직전 창과 항목을 다시 비교합니다. `Commands`는 명령 해석과 로컬 제약을, `Gateway`는 서버 통신을 담당합니다.
- 접근성 정보가 없는 캔버스에서는 이름으로 찾기가 어렵습니다. 유효한 창을 확인할 수 없거나 보호된 입력창이 있으면 클릭을 중단합니다. 민감한 버튼을 모두 식별할 수는 없습니다. 자주 변하는 목록에서는 다시 요청해야 할 수 있습니다. 기기 제조사와 앱에 따라 동작이 다릅니다.

[OpenAI Skydive](https://openai.com/index/meet-skydive/)와 공개 프로젝트에서 아이디어를 얻어 별도로 개발했습니다. OpenAI, Google, Meta와 제휴 관계가 없습니다. Google Play에서 승인받은 제품이 아닙니다. 스토어에 제출한다면 [접근성 서비스 API 정책](https://support.google.com/googleplay/android-developer/answer/10964491?hl=ko)을 검토하세요.

[MIT 라이선스](LICENSE) · Gradle Wrapper는 [Gradle의 Apache 2.0 라이선스](https://github.com/gradle/gradle/blob/v8.11.1/LICENSE)를 따릅니다.
