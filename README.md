# Fasting Tracker · Android

식사와 단식 시간을 기록하는 Kotlin 앱입니다. 홈에서 단식을 시작하고 앱을 닫은 뒤에도 알림과 위젯에서 경과 시간을 확인할 수 있습니다. 식사 기록만 추가할 수도 있습니다.

[Spring Boot API](https://github.com/cjfwls2639/fasting-tracker) · [상태 관리와 실기기 테스트](docs/verification.md) · [화면 전환 코드](app/src/main/java/com/github/cjfwls2639/fastingtracker/navigation/AppNavigation.kt)

**Kotlin · Jetpack Compose · Navigation · Retrofit · OkHttp · DataStore · Credential Manager**

## 홈에서 가장 자주 하는 행동

| 초기 화면 | 개편한 화면 |
|:---:|:---:|
| <img src="docs/images/home-before.webp" width="225" alt="초기 홈의 단식 시작 버튼과 기록 메뉴, 하단 로그아웃 버튼"> | <img src="docs/images/home-lakeside.webp" width="225" alt="호수 배경 홈과 최근 기록, 단식 시작과 식사 추가, 하단 세 탭"> |

2026년 12월 17일 개발 중 촬영한 실기기 화면입니다. 이후 버전에서는 최근 기록을 최대 6건까지 표시합니다.

- **단식 시작과 식사 추가**를 화면 아래에 나란히 배치했습니다. 로그아웃은 계정 메뉴로 옮겼습니다.
- **식사 기록 · 홈 · 단식 기록** 순서로 하단 탭을 구성했습니다. 홈에서 최근 식사와 단식을 시간순으로 보고, 기록을 눌러 수정할 수 있습니다.
- **식사 저장과 단식 종료**는 분리했습니다. 단식 중에 식사를 기록하면 단식이 계속된다고 안내합니다. 사용자가 종료 여부를 선택합니다.

## 어떤 코드를 보면 될까?

| 사용자 상황 | 구현 |
|---|---|
| 식사를 저장하고 그 시각부터 단식을 시작하고 싶다 | [FastingFlow](app/src/main/java/com/github/cjfwls2639/fastingtracker/ui/FastingFlow.kt)가 저장 시각과 최신 기록을 비교해 시작을 제안합니다. |
| 탭을 여러 번 이동해도 타이머가 이어져야 한다 | [FastingTimerService](app/src/main/java/com/github/cjfwls2639/fastingtracker/service/FastingTimerService.kt)가 시작 시각을 기준으로 경과 시간을 계산하고 알림·위젯을 갱신합니다. |
| 여러 API가 한꺼번에 401을 받았다 | [UnauthorizedInterceptor](app/src/main/java/com/github/cjfwls2639/fastingtracker/network/UnauthorizedInterceptor.kt)가 갱신 요청을 직렬화하고 현재 토큰을 다시 읽습니다. |
| 계정을 바꾸는 도중 이전 요청이 완료됐다 | [TokenManager](app/src/main/java/com/github/cjfwls2639/fastingtracker/data/TokenManager.kt)가 요청 당시의 세션과 저장된 세션을 비교합니다. |
| Google과 이메일 로그인 방법을 함께 쓰고 싶다 | [GoogleLinkDialog](app/src/main/java/com/github/cjfwls2639/fastingtracker/ui/GoogleLinkDialog.kt)와 [InitialPasswordDialog](app/src/main/java/com/github/cjfwls2639/fastingtracker/ui/InitialPasswordDialog.kt)가 기존 로그인 방법에 따라 본인 확인을 안내합니다. |

## 개발 환경과 실행

Android Studio에서 이 프로젝트를 엽니다. CI는 JDK 21을 사용합니다. compileSdk와 targetSdk는 37, minSdk는 26입니다.

1. [app/build.gradle.kts](app/build.gradle.kts)의 debug와 release에 있는 `BASE_URL`을 확인합니다. 개인 테스트에는 자신의 HTTPS API 주소를 사용하고 끝에 `/`를 붙입니다. 앱은 평문 HTTP를 허용하지 않습니다.
2. 본인 Firebase 프로젝트에서 패키지 `com.github.cjfwls2639.fastingtracker`의 설정을 받아 `app/google-services.json`에 둡니다.
3. Google 로그인은 해당 빌드에 서명한 인증서의 SHA-1과 패키지를 Android OAuth 클라이언트에 등록합니다. `app/src/main/res/values/google_sign_in.xml`의 `google_web_client_id`와 서버의 `GOOGLE_CLIENT_ID`에 같은 웹 클라이언트 ID를 설정합니다. 앱에 클라이언트 보안 비밀을 넣지 않습니다.
4. 프로젝트 루트에서 다음 명령으로 단위 테스트와 디버그 빌드를 실행합니다.

```powershell
.\gradlew.bat testDebugUnitTest --no-configuration-cache --no-daemon
.\gradlew.bat assembleDebug
```

디버그 APK는 `app/build/outputs/apk/debug/`에 생성됩니다. 디버그 빌드에는 배포용 서명 키가 필요하지 않습니다.

## 배포와 검증

[Android Release 워크플로](.github/workflows/android-release.yml)는 main 푸시 시 단위 테스트와 서명 APK 빌드를 실행하고 GitHub에 사전 릴리스를 생성합니다. 서명에는 `ANDROID_KEYSTORE_BASE64`와 `ANDROID_KEYSTORE_PASSWORD`를 사용합니다. 키 파일은 러너의 임시 경로에서 관리합니다.

[실기기 검증 기록](docs/verification.md)에는 계정 전환, 단식 복원, 위젯 초기화, 입력 길이 제한 등 여섯 가지 확인 결과를 정리했습니다. V1은 서버 연결이 필요하며, 위젯은 상태 표시용입니다. Google Play 출시는 진행하지 않았습니다.
