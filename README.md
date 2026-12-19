# Smartuse for Android

한국어 · [English](README.en.md) · [Smartuse for iPhone](https://github.com/SongJunX/smartuse-iphone)

**“검색 찾아줘.”** 화면에서 검색 버튼에 테두리가 생깁니다. **“서울숲 입력.”** 입력란이 선택되어 있다면 바뀔 내용을 먼저 보여 줍니다.

Android 10 이상에서 한국어·영어 음성이나 글로 앱을 한 단계씩 조작하는 실험용 도우미입니다. 기본 명령은 기기에서 해석합니다. 인터넷이나 계정 없이 연습할 수 있습니다. 자연어로 다음 단계를 제안받을 때만 선택적으로 직접 운영하는 AI 서버를 사용합니다.

## 언어 설정

처음에는 기기의 언어를 따르고, 지원하는 언어가 없으면 영어로 표시됩니다. 상단 **KO ▾ / EN ▾**를 눌러 **시스템 기본값**, **한국어**, **English** 중에서 고르세요. Android 13 이상에서는 [Android 앱별 언어 설정](https://developer.android.com/guide/topics/resources/app-languages?hl=ko)과 연동됩니다. Android 10~12에서는 기기에 언어 선택만 저장합니다.

- 음성 인식은 선택한 언어에 맞춰 한국어(한국) 또는 영어(미국)를 요청합니다. 해당 언어의 음성 모델이 설치되어 있어야 기기 내 인식이 가능합니다.
- 글로 쓰는 명령은 두 언어 모두 인식합니다. **연습하기**에서 “음악 눌러줘”와 “Tap Music”은 같은 카드를 바꿉니다. 다른 앱의 버튼 이름은 실제 화면에 적힌 그대로 말해 주세요. 예를 들어 한국어 앱에서는 “Tap 검색”도 쓸 수 있습니다.
- 동작 승인과 차단 안내는 선택한 언어로 표시합니다. AI 답변은 요청 문장의 언어를 따르도록 설정했습니다.

아래는 언어 선택 버튼을 추가하기 전 촬영한 한국어 연습 화면입니다.

<p align="center">
  <img src="docs/practice.png" width="32%" alt="Smartuse의 음성 명령 연습 화면">
  <img src="docs/active.png" width="32%" alt="음악을 켜고 조명을 표시한 연습 공간">
  <img src="docs/control.png" width="32%" alt="접근성 권한과 앱 제어 안내">
</p>

[설계 비교](docs/RESEARCH.ko.md) · [데이터 처리와 한계](SECURITY.md) · [AI 서버](server/README.md) · [검증 가이드](docs/TESTING.md)

## 직접 실행하기

JDK 17, Android SDK Platform 35, Build Tools 35.0.0이 필요합니다. Android Studio에서 이 디렉터리를 열거나 SDK 위치를 `ANDROID_HOME`으로 지정한 뒤 실행하세요. Gradle Wrapper가 최초 실행 시 빌드 도구와 의존성을 내려받습니다.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

디버그 APK는 개발 및 테스트용입니다. 공개 배포 전에는 본인 소유의 앱 ID, 별도 서명 키와 버전 체계를 준비하세요. 키와 토큰을 저장소에 커밋하지 마세요.

## 1분 안에 체험하기

1. **연습하기**에서 **음악 눌러줘**를 선택하세요. 음악 카드가 켜집니다. 파란 파형을 눌러 직접 말하거나 입력란에 **조명 찾아줘**를 적어 보세요. 연습 공간은 실제 조명이나 음악 앱과 연결되지 않습니다.
2. **앱 제어**에서 권한 안내를 확인하세요. 동의한다면 Android 접근성 설정에서 Smartuse를 켜고 돌아와 **동의하고 앱 선택하기**를 누르세요. 민감한 정보가 없는 앱으로 시작하세요. Android에서 설정 접근을 제한하는 경우 [Google의 제한 설정 안내](https://support.google.com/android/answer/12623953?hl=ko)를 먼저 확인하세요.
3. 선택한 앱에서 떠 있는 파형을 누르세요. 파형을 끌어 위치를 바꿀 수 있습니다. 글로 입력하거나 **음성 입력**으로 받아쓴 뒤 **명령 확인**을 누르세요.
4. 위치 찾기는 바로 표시됩니다. 다른 동작은 제안한 항목과 내용을 확인하고 **실행**을 눌러야 합니다. 화면이 달라졌으면 명령을 다시 요청하세요.
5. **종료**를 누르거나 파형을 길게 누르세요. **접기**는 현재 요청만 취소합니다. 세션은 최대 5분이며, 기기가 잠기거나 화면이 꺼져도 종료됩니다. Android 접근성 권한은 별도로 설정에서 끌 수 있습니다.

### 명령 예시

| 요청 | 동작 |
| --- | --- |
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

1. **앱 제어 → AI 연결 설정**에서 서버 기본 주소와 토큰을 넣고 적용하세요. 위 개발 환경의 주소는 `http://127.0.0.1:8787`입니다. 그 외 주소는 HTTPS만 지원합니다.
2. 앱을 고른 뒤 파형을 누르고 목표를 입력하세요. **AI 제안**을 누르면 전송할 서버 주소, 요청과 화면 항목 목록이 표시됩니다. 개인정보가 보이면 취소하세요.
3. **전송**을 누르면 한 번만 제안을 요청합니다. 제안이 동작인 경우 **실행**을 별도로 눌러야 합니다. 자동으로 다음 단계를 반복하지 않습니다.

## 구현과 범위

- `MainActivity`, `ListenActivity`가 연습 공간과 권한 안내, 음성 입력을 담당합니다.
- `GuideService`, `Controls`가 한 앱으로 제한한 세션, 이동식 제어창, 만료와 취소를 관리합니다.
- `Screen`이 화면 요소를 수집하고 실행 직전 창과 항목을 다시 비교합니다. `Commands`는 명령 해석과 로컬 제약을, `Gateway`는 서버 통신을 담당합니다.
- 접근성 정보가 없는 캔버스, 게임 화면이나 보호된 입력창은 제어할 수 없습니다. 자주 변하는 목록에서는 다시 요청해야 할 수 있습니다. 기기 제조사와 앱에 따라 동작이 다릅니다.

[OpenAI Skydive](https://openai.com/index/meet-skydive/)와 공개 프로젝트에서 아이디어를 얻어 별도로 개발했습니다. OpenAI, Google, Meta와 제휴 관계가 없습니다. Google Play에서 승인받은 제품이 아닙니다. 스토어에 제출한다면 [접근성 서비스 API 정책](https://support.google.com/googleplay/android-developer/answer/10964491?hl=ko)을 검토하세요.

[MIT 라이선스](LICENSE) · Gradle Wrapper는 [Gradle의 Apache 2.0 라이선스](https://github.com/gradle/gradle/blob/v8.11.1/LICENSE)를 따릅니다.
