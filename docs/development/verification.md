# 코드 검증 가이드

저장소 루트에서 Gradle Wrapper 9.1.0을 사용한다. JDK 17을 `JAVA_HOME`에 설정하고 Android SDK의 `platforms;android-36` 및 `build-tools;36.0.0`을 설치한다. `ANDROID_HOME`이나 로컬 `local.properties`의 `sdk.dir`에 SDK 경로를 지정한다. 최초 실행은 Gradle 배포본과 의존성을 내려받을 수 있는 환경에서 진행한다.

격리 세션의 기본 Android 사용자 홈에 쓸 수 없으면 쓰기 가능한 디렉터리를 만들고 `ANDROID_USER_HOME`으로 지정한다. Gradle 사용자 홈도 격리할 때는 `GRADLE_USER_HOME`을 지정한다. 연결 테스트용 ADB 서버를 분리했다면 `adb devices`와 Gradle에서 같은 `ANDROID_ADB_SERVER_PORT`를 사용한다.

| 작업 | Windows PowerShell | Linux와 macOS |
| --- | --- | --- |
| 표준 검증 | `./gradlew.bat verify` | `./gradlew verify` |
| Debug APK 빌드 | `./gradlew.bat :app:assembleDebug` | `./gradlew :app:assembleDebug` |
| JUnit 단위 테스트 | `./gradlew.bat :domain:test :app:testDebugUnitTest` | `./gradlew :domain:test :app:testDebugUnitTest` |
| Android lint | `./gradlew.bat :app:lintDebug` | `./gradlew :app:lintDebug` |
| 패키징된 APK 정책 | `./gradlew.bat :app:verifyDebugApkPolicy` | `./gradlew :app:verifyDebugApkPolicy` |
| Android 연결 테스트 | `./gradlew.bat :app:connectedDebugAndroidTest` | `./gradlew :app:connectedDebugAndroidTest` |

Windows Paseo의 `build`, `test`, `lint`, `verify` 스크립트에서도 같은 명령을 실행할 수 있다. [Paseo 설정](../../paseo.json)

## 표준 검증

`verify`는 debug APK 빌드, Kotlin 도메인과 Android 앱의 JUnit 단위 테스트, debug lint 및 APK 정책 검사를 실행한다. 필수 태스크를 제외하거나 건너뛰면 실패한다. Gradle이 현재 입력에 유효하다고 판정한 기존 결과와 캐시도 사용한다. 도메인과 앱 각각에서 실행된 테스트가 결과에 없으면 실패한다.

Android Gradle Plugin이 생성한 debug APK를 SDK Build-Tools 36.0.0의 `aapt2`로 열어, APK 안의 매니페스트에서 다음을 확인한다.

- 요청 권한은 `android.permission.PACKAGE_USAGE_STATS` 한 건이어야 한다. `INTERNET`과 `QUERY_ALL_PACKAGES`를 포함한 추가 권한이 발견되면 실패한다.
- 애플리케이션의 `android:allowBackup`은 명시적으로 `false`여야 한다. 사용자 정의 백업 에이전트는 허용하지 않는다.
- `android:dataExtractionRules`가 가리키는 APK 내부 XML도 확인한다. 모든 리소스 구성에서 클라우드 백업과 기기 간 전송 각각에 대해 Android의 백업 영역 9개에서 루트 경로(`.`)를 제외해야 한다. [Android 자동 백업 규칙](https://developer.android.com/identity/data/autobackup#xml-syntax)
- `queries`에는 `android.intent.action.MAIN`과 `android.intent.category.LAUNCHER`를 포함한 인텐트 한 건만 허용한다.
- APK가 없거나 매니페스트, 리소스 테이블 또는 백업 규칙 XML을 읽을 수 없으면 실패한다.

## Android 연결 테스트와 데이터 흐름 검토

최소 설치 버전은 Android 13(API 33)이다. [승인된 복수 앱 조회 개정](../../changes/archive/CHG-20261129-usage-multi-app/proposal.md#승인-및-종료-기록)은 API 33·34에서 운영체제의 시간 범위 조회를 사용하고, API 35 이상에서는 운영체제에 선택 앱의 패키지 목록과 이벤트 유형을 지정한다. 두 경로에서 선택한 앱·기간·활동 유형을 확인한 뒤 앱별 집계에 넘긴다.

격리된 API 33·34·35 에뮬레이터를 한 대씩 실행하고 비행기 모드에서 테스트용 앱만 사용한다. `adb devices`로 검증 대상이 한 대인지 확인한 뒤 표의 연결 테스트 명령을 실행한다. 모든 버전에서 복수 앱의 실제 조회와 앱별 결과, 미선택 앱 필터링, 권한 거부·허용·철회, 선택 목록 저장·삭제와 합성 리포트를 확인한다. 운영체제 쿼리의 패키지·유형 필터 검사는 API 35 이상에서 실행한다. 연결 테스트는 표준 검증과 별도로 실행한다.

실제 Android 어댑터의 패키지·이벤트 유형 필터와 권한 상태, 관찰 및 합성 화면은 연결 테스트와 코드 검토에서 확인한다. 데이터가 메모리에서만 처리되는지와 원시 이벤트의 저장·로그·전송 경로는 소스 검토로 확인한다. APK 정책 검사는 debug APK의 매니페스트와 백업 규칙의 선언을 정적으로 확인한다.

## 결과 확인

- 도메인 JUnit XML은 `domain/build/test-results/test/`에, 앱 JUnit XML은 `app/build/test-results/testDebugUnitTest/`에 생성된다.
- `verify`는 GitHub의 `main`과 `ci/sdlc-level-3-verification-base` 대상 PR의 병합 검증용 커밋에서도 동일한 명령으로 실행하도록 구성했다. 실패 요약에는 확인 가능한 테스트 수와 실패·오류·건너뜀 수만 표시한다. GitHub에서 필수 검사로 적용됐는지는 별도로 확인한다. [워크플로](../../.github/workflows/verify.yml)
- 검증 명령, 도구 버전, 종료 코드, 실패 원인 또는 미실행 사유를 변경 기록에 남긴다. [변경 기록](../../changes/README.md)
