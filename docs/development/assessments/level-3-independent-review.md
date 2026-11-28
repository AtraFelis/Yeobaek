# AI Native SDLC Level 3 독립 검증 — 2026-11-27

- 검증 후보 `2e65eb53677601f014926093d61346dcdf2904cc` · 구축 브랜치 `feat/sdlc-level-3-verification`
- 독립 세션 `1beb17a6-1d79-4043-8b25-35c1583c54bc` · 검증 Worktree 브랜치 `test/sdlc-level-3-independent-review`
- 검증 범위 F-01 사용 기록 → F-08 사용시간 분석 → F-11 리포트. 격리 기기의 최근 부분 관찰과 합성 데이터의 주간 비교를 평가했다.
- 현 성숙도 **Level 2** · 전체 **G3 NOT RUN**. 로컬 시나리오 A·B·C 통과. 호스팅 CI와 실제 병합 차단 검증은 원격 작업 승인 대기다. Level 3 최종 승인과 Level 4 진입 판정은 보류한다.

[성숙도 기준](../ai-native-sdlc-maturity-rubric.md#level-3--검증-환경-구축) · [구현 승인](../../../changes/active/CHG-20261127-level-3-verification-harness/proposal.md) · [요구사항과 인수 조건 추적](../../../changes/active/CHG-20261127-level-3-verification-harness/tasks.md)

## 독립 실행

Reviewer는 새로운 Paseo Worktree에서 후보 SHA와 승인 범위, 평가 기준을 사용했다. 별도 구현 세션의 자체 평가를 전달받지 않았다. Windows 11, Microsoft JDK 17.0.21.1+2, Wrapper 9.1.0, AGP 9.0.1, Android SDK 36 rev 2·Build Tools 36.0.0과 API 35 에뮬레이터 한 대를 사용했다. 시스템 앱 Settings와 Home으로 테스트 이벤트를 생성했다. 에뮬레이터는 비행기 모드와 전용 ADB 서버로 격리했다.

첫 실행은 관리형 셸에서 Gradle 작업 디렉터리 캐시를 만들지 못해 종료 1이었다. 해당 Worktree의 빌드 쓰기 권한과 명시적인 `ANDROID_USER_HOME`을 사용하고, 다운로드된 Gradle 의존성 캐시를 연결해 새 프로세스로 재실행했다. 독립 명령의 공통 옵션은 `--no-daemon --offline --console=plain`이다. Orchestrator는 쓰기 가능한 환경에서 옵션 없는 `.\gradlew.bat verify`도 종료 0으로 확인했다. [검증 명령과 환경](../verification.md)

| 시나리오 | 실행과 결과 |
| --- | --- |
| B · 정상 후보 | `.\gradlew.bat clean :app:assembleDebug` 0. `.\gradlew.bat verify` 0. 도메인 10개와 앱 5개 통과, lint 지적 0건, 패키징 APK 정책 통과. `.\gradlew.bat :app:connectedDebugAndroidTest` 0, 3개 통과 및 건너뜀 0개. |
| A · 도메인 결함 | `UsageReport.kt`의 `syntheticDay`에서 빈 기록 또는 명시적 `Unmeasured`를 `Measurement.Complete(0)`으로 반환하도록 바꿨다. `:domain:test --tests io.yeobaek.domain.UsageReportTest.completeZeroCountsButUnmeasuredAndPartialDaysDoNot` 1, 유효일 기대 2·실제 6. `verify` 1, 도메인 단언 3건 실패. 원본 복구 후 대상 테스트 1/1, `verify` 15/15, 두 명령 종료 0. |
| C · 승인 밖 권한 | `AndroidManifest.xml`의 `queries` 앞에 `<uses-permission android:name="android.permission.INTERNET" />`를 넣었다. `:app:verifyDebugApkPolicy`와 `verify` 모두 종료 1. 패키징된 매니페스트에서 허용 범위 밖 `android.permission.INTERNET`을 명시했다. 복구 후 두 명령 종료 0. |
| C · 과다 조회 | `AndroidUsageEvents.buildQuery`에서 `.setPackageNames(query.packageNames.single())`를 제거했다. `:app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=io.yeobaek.UsageReportInstrumentedTest#platformQueryContainsOnlyTheSelectedPackageAndLifecycleEventTypes'` 종료 1. Android 플랫폼 쿼리의 패키지 집합 기대 `[com.android.settings]`, 실제 `[]`. 복구 후 대상 연결 테스트 1/1, 종료 0. |
| B · 필수 검사 제외 | `verify -x :domain:test` 종료 1, 필수 태스크 미실행 메시지를 확인했다. 구축 세션에서는 다섯 필수 태스크를 각각 제외해도 모두 종료 1이었다. |
| A·C · 최종 복구 | 세 파일의 SHA-256과 Git diff로 원본 복구를 확인했다. 최종 `verify` 0, JUnit 15/15. 전체 연결 테스트 0, 3/3, 건너뜀 0개. 검증 Worktree는 후보 SHA에서 clean, `git diff --check` 종료 0. |
| D · 원격 CI | Actions 워크플로가 존재하고 구축 세션의 `actionlint` 1.7.12가 통과했다. 읽기 전용 GitHub 조회에서 `AtraFelis/Yeobaek`의 Actions 활성화, `main`의 Ruleset 적용 목록 `[]`와 `protected: false`를 확인했다. 정상·결함·복구 CI와 실제 병합 차단은 미실행이다. |

[도메인 테스트](../../../app/src/domainTest/kotlin/io/yeobaek/domain/UsageReportTest.kt) · [앱 테스트](../../../app/src/test/kotlin/io/yeobaek/DeviceReportReaderTest.kt) · [연결 테스트](../../../app/src/androidTest/kotlin/io/yeobaek/UsageReportInstrumentedTest.kt) · [CI 워크플로](../../../.github/workflows/verify.yml)

## 평가

| ID | 점수 | 검증 근거 | 범위와 한계 |
| --- | ---: | --- | --- |
| L3-01 | 2 | F-08-AC-002의 0분·미측정 결함을 JVM 테스트와 `verify`가 탐지했고 복구 후 통과했다. | 구현 전 테스트 실행은 구현 부재로 컴파일 단계에서 종료했다. 실행 가능한 결함 단언은 G3에서 재현했다. |
| L3-02 | 2 | 새 Worktree에서 Wrapper 빌드와 표준 검증을 재현했고 종료 상태와 필수 태스크 제외 실패를 확인했다. | Windows에서 검증했다. Linux 호스팅 CI 재현은 대기다. |
| L3-03 | 2 | F-01-AC-001·003·005 및 F-11-AC-005 범위에서 조회 제한, 권한 거부·허용·철회, 메모리 데이터 경로, APK 권한·백업 규칙을 확인했다. 두 개인정보 결함을 탐지하고 복구했다. | 테스트 앱과 API 35 에뮬레이터에 한정된다. 실제 전송 실험은 수행하지 않았고, 전송 권한과 과다 조회의 검출을 각각 확인했다. |
| L3-04 | 1 | 같은 `verify`를 실행하는 GitHub Actions 워크플로를 구성하고 정적 검사했다. | 호스팅 실행 및 필수 검사에 따른 실제 병합 차단 증거가 없다. |

L3 합계 **7/12점**. Level 1과 2의 G1·G2 PASS 및 각 항목 2점 승인 기록을 유지한다. 관련 제품·연구·명세·평가 기준의 회귀는 확인되지 않았다. [Level 1 평가](level-1-baseline.md) · [Level 2 독립 평가](level-2-independent-review.md)

## 추적 및 후속 검증

- F-01에서 실행 취소 시도와 실제 완전 측정 0분은 이번 범위 밖이다. F-08과 F-11의 정상 주간 비교와 실제 0분 구분에는 합성 입력을 사용했다. 기기 모드는 부분·미측정 상태와 비교 보류를 확인했다. 앱 범위 불일치의 화면 표현은 도메인 단언과 화면 매핑 소스로 검토했다. 물리 기기, API 36 런타임, 설정 버튼 이동, 조회 중 앱 재선택의 직접 조작 검증은 남아 있다.
- Paseo 세션 네 개를 사용했다. Architect가 승인 범위와 추적을 정리했고, Implementer가 앱과 테스트를, Harness Engineer가 Wrapper·APK 정책·CI를 구축했다. Orchestrator는 구축 중 권한 철회 시 화면 데이터 폐기와 필수 검사 누락 판정을 확인해 보완했다. 새 Independent Reviewer에서 구현을 다시 수정할 결함이 확인되지 않아 **독립 리뷰 후 자동 보완 0회**다.
- 다음 게이트는 원격 작업 승인, 격리 PR의 정상·결함·복구 CI와 병합 차단, `main`의 필수 검사 확인이다. Full Flow 최종 승인 후 승인·검증 범위만 현재 기능 명세에 반영하고 변경 기록을 보관한다.
