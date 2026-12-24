# Fasting Tracker Android

식사와 단식 시간을 기록하는 Kotlin 기반 Android 앱입니다.

## 디버그 빌드

1. Android SDK 37을 설치합니다.
2. `app/google-services.json`이 없으면 [예시 파일](app/google-services.example.json)을 해당 경로에 복사합니다.
3. `./gradlew testDebugUnitTest assembleDebug --no-configuration-cache`로 테스트와 빌드를 실행합니다.

실제 사용하려면 [서버 주소](app/build.gradle.kts)와 Firebase 설정을 바꿔야 합니다. Google 로그인에는 [웹 클라이언트 ID](app/src/main/res/values/google_sign_in.xml)도 필요합니다.

[테스트 기록](docs/verification.md)
