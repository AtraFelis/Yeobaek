# Android 13·14 사용 정보 조회 작업과 검증

[승인 상태](proposal.md#승인-및-종료-기록) · [변경 명세와 인수 조건](spec-delta.md) · [기술 설계](design.md)

| 작업 | 완료 조건 |
| --- | --- |
| 플랫폼 이벤트 경로 추가 | Android 13·14에서 시간 범위로 조회하고 두 버전 경로에서 패키지·기간·유형 필터를 적용한다. |
| 화면과 권한 문구 연결 | 앱 선택과 실제 조회를 Android 13 이상에서 열고 Android 13·14에서 일시적으로 받는 이벤트 범위를 알린다. |
| 검증 | `./gradlew.bat verify`로 빌드, JUnit, lint, APK 정책을 확인한다. 격리 API 33·34·35 에뮬레이터에서 권한 거부·허용·철회, 실제 조회와 합성 리포트 표시를 확인한다. 테스트용 앱 두 개의 활동을 만들어 미선택 앱 이벤트가 집계에 포함되지 않는지 확인하고, 소스에서 미선택 이벤트의 저장·로그·전송 경로를 검토한다. |

## 검증 결과

2026-11-29(한국 시간), `r1` 로컬 구현 후보를 검증했다. Windows 11, Temurin JDK 17.0.21.1, Gradle 9.1.0, SDK 플랫폼 36 개정 2 및 Build Tools 36.0.0을 사용했다. 연결 테스트는 Android Emulator 37.3.10의 Google APIs x86_64 이미지로 한 대씩 실행했다. 전용 ADB 서버, 비행기 모드, Wi-Fi와 모바일 데이터 비활성화를 확인한 뒤 실행했다. [검증 명령](../../../docs/development/verification.md)

| 검증 | 결과 |
| --- | --- |
| `.\gradlew.bat verify --console=plain` | 종료 0. debug APK 빌드, 도메인 단위 테스트 10개와 앱 단위 테스트 5개, lint 지적 0건, APK 권한·가시성·백업 정책 확인 |
| API 33 이미지 개정 17 · `.\gradlew.bat :app:connectedDebugAndroidTest --console=plain` | 종료 0. 2개 통과, 실패·오류·건너뜀 0개 |
| API 34 이미지 개정 14 · 같은 연결 테스트 | 종료 0. 2개 통과, 실패·오류·건너뜀 0개 |
| API 35 이미지 개정 9 · 같은 연결 테스트 | 종료 0. 3개 통과, 실패·오류·건너뜀 0개. 운영체제 쿼리의 패키지·기간·이벤트 유형 검사를 추가로 실행했다. |

- **F-01-AC-001·005** 테스트용 Android 설정 앱과 홈 런처의 실제 활동 이벤트를 같은 기간에 만들고 두 앱의 관찰 구간을 확인했다. 조회 어댑터의 반환 목록을 선택 앱 이벤트에서 계산한 기대 목록과 대조했다. 소스에서 패키지·기간·유형 확인이 활동 이름을 읽기 전에 이뤄지고, 미선택 이벤트의 별도 목록·저장·로그·백업·전송 경로가 없음을 확인했다. [실제 조회 어댑터](../../../app/src/main/kotlin/io/yeobaek/AndroidUsageEvents.kt)
- **F-01-AC-003** 세 버전에서 권한 거부가 미측정, 허용 후 조회가 부분 관찰로 표시되고, 철회하면 이전 결과와 선택이 사라지는 것을 확인했다. Android 13·14 안내에는 다른 앱 이벤트의 일시 수신 가능성과 선택 앱만 집계한다는 설명이 표시됐다.
- **F-11-AC-002·003** 실제 조회 화면에서 비교 보류 사유를, 합성 리포트에서 유효한 0분·관찰 공백·주간 비교를 각각 확인했다. [연결 테스트](../../../app/src/androidTest/kotlin/io/yeobaek/UsageReportInstrumentedTest.kt)

물리 기기와 원격 CI에서 이 후보를 검증하는 작업은 미실행이다.

## 명세 동기화

- 개발자 최종 승인 2026-11-29(한국 시간), 기준 `f1fb2d0`의 로컬 구현 개정 `r1`. [승인 및 종료 기록](proposal.md#승인-및-종료-기록)
- 승인 시점 구현 차이의 SHA-256은 `40a91e55aa60934eda14ece206318e59087feceb598f6050a215b3ec421ec0ea`이다. `git -c core.autocrlf=false diff --no-ext-diff --no-textconv --binary f1fb2d0 --`에 아래 경로를 순서대로 전달한 출력의 원시 바이트를 사용했다.
  1. `app/build.gradle.kts`
  2. `app/src/main/kotlin/io/yeobaek/AndroidUsageEvents.kt`
  3. `app/src/main/kotlin/io/yeobaek/DeviceReportReader.kt`
  4. `app/src/main/kotlin/io/yeobaek/MainActivity.kt`
  5. `app/src/main/res/values/ids.xml`
  6. `app/src/main/res/values/strings.xml`
  7. `app/src/androidTest/kotlin/io/yeobaek/UsageReportInstrumentedTest.kt`
- [F-01](../../../docs/features/usage-tracking/spec.md#승인된-동작과-검증)에 Android 13 이상 조회, 버전별 필터와 권한 안내를 반영했다. [F-11](../../../docs/features/progress-report/spec.md#승인된-동작과-검증)에 API 33·34·35에서 확인한 인수 범위를 기록했다.
- [기능 인덱스](../../../docs/features/README.md)와 [검증 가이드](../../../docs/development/verification.md)에 승인 개정을 연결했다. 변경 묶음은 같은 변경 ID로 보관한다.
