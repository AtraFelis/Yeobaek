# ADR-001 Android 검증 앱과 순수 Kotlin 규칙

- 변경 `CHG-20261127-level-3-verification-harness` · 기준 `a78c534`
- 상태 **제한된 범위 최종 승인**, 2026-11-28. [구현 승인 이력과 최종 승인 범위](proposal.md#승인-및-종료-기록)

## 결정

Android 앱은 Kotlin과 Android Views를 사용한다. Android Gradle Plugin은 9.0.1로 고정하고 내장 Kotlin 2.2.10을 사용한다. 순수 Kotlin/JVM 모듈은 Kotlin 2.2.10으로 맞춘다. Gradle Wrapper는 9.1.0, 빌드 JDK는 17로 고정한다. `minSdk`는 35, `compileSdk`와 `targetSdk`는 36이다. 단위 검증은 JUnit을 사용한다. Android 연결 테스트는 별도 태스크로 둔다. 빌드 환경과 버전의 결합은 공식 호환성 표에서 확인했으며 실제 빌드는 검증 단계에서 실행한다. [AGP 9.0.1 호환성 및 내장 Kotlin](https://developer.android.com/build/releases/agp-9-0-0-release-notes)

API 35부터 제공되는 `UsageEventsQuery`에 패키지와 이벤트 유형을 지정한 조회만 사용한다. 앱은 사용 정보 접근, 런처 선택, Android 이벤트 변환과 화면을 맡는다. 순수 Kotlin 규칙은 Android SDK 없이 이벤트·기간과 측정 상태를 검증할 수 있게 한다. 처리·표시 데이터와 복구는 [기술 설계](design.md)에 기록한다. [Android UsageEventsQuery](https://developer.android.com/reference/android/app/usage/UsageEventsQuery)

## 검토한 대안

| 대안 | 이번 변경에서의 판단 |
| --- | --- |
| API 34 이하 지원 | 해당 플랫폼에는 패키지·이벤트 유형을 지정하는 조회 API가 없다. 넓게 받은 실제 이벤트를 앱에서 걸러 내는 방식은 이번 수집 한도를 넘긴다. |
| Compose 또는 교차 플랫폼 UI | 한 화면의 Android 검증 범위에는 Views로 플랫폼 연동을 직접 구현할 수 있다. 다른 UI 체계 도입 여부는 후속 제품 결정이다. |
| 앱 모듈에 플랫폼·계산 규칙 배치 | 앱과 순수 Kotlin 모듈을 분리하면 집계와 비교 규칙을 JVM에서 독립 재실행할 수 있고, 에뮬레이터 검증을 권한·수집·화면으로 좁힐 수 있다. |
| 실제 이력 저장 후 주간 비교 | 승인된 메모리 전용 조회와 완전 측정 제약을 벗어난다. 유효일 및 비교 규칙은 합성 경로에서 확인한다. |

## 결과와 검증

기기 지원 범위는 Android API 35 이상으로 제한된다. 실제 모드는 플랫폼 권한과 이벤트 제공 범위 때문에 부분 관찰 또는 미측정으로 표시한다. Android의 시간대 경계와 권한·조회 실패는 [설계의 상태 전환과 경계 규칙](design.md)으로 처리한다. [표준 검증과 독립 리뷰 계획](tasks.md)은 빌드, JVM, APK 및 Android 실행 증거를 각각 추적한다. 후속 플랫폼, UI 및 데이터 처리 결정에는 해당 범위의 별도 검토가 필요하다.
