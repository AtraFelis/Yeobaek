# 합성 리포트의 반올림 0분 표시

- 변경 ID `CHG-20261129-report-rounded-zero`
- Quick Flow · 기존 표시 기준에 맞추는 국소 수정
- 상태 `완료`
- 기준 커밋 `14ce219fd9c81927afca563aca2df02ec1df0395`
- [F-11-AC-003](../../../docs/features/progress-report/spec.md#인수-조건) · [승인된 합성 리포트 표시 기준](../CHG-20261127-level-3-verification-harness/design.md#합성-주간-비교-및-리포트)

## 재현과 원인

완전 측정일이 각각 7일인 두 합성 주간에서 이전 주 첫날의 사용시간을 20초, 나머지는 0초로 둔다. 최근 주에는 모두 0초를 둔다. 기존 일평균과 주간 총계는 양수인 이전 주 값도 일반 0분 문구에 넣어 최근 주의 실제 0분과 구분할 수 없다. 일별 보기와 주간 변화 표시에는 이미 반올림 여부를 설명하는 처리가 있다.

화면에서 원본 집계값이 양수이고 분 단위 결과가 0인 경우에만 반올림 문구를 쓴다. 계산, 권한, 조회와 데이터 처리에는 영향이 없다.

## 검증 기록

- 검사 `UsageReportInstrumentedTest.syntheticSummaryDistinguishesRoundedZeroFromMeasuredZeroAndMissing`
- 환경 Windows, JDK 17.0.21.1, Gradle 9.1.0. API 33·34·35 격리 에뮬레이터를 전용 ADB에 한 대씩 연결하고 비행기 모드에서 실행했다.
- 수정 전 API 35의 `./gradlew.bat :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=io.yeobaek.UsageReportInstrumentedTest#syntheticSummaryDistinguishesRoundedZeroFromMeasuredZeroAndMissing' --offline --console=plain` 종료 1. 이전 주의 양수 일평균과 총계가 둘 다 그대로 `0분`으로 표시되어 회귀 테스트가 실패했다.
- 수정 후 `./gradlew.bat :app:connectedDebugAndroidTest --offline --console=plain` 종료 0. API 33·34에서 각각 3개, API 35에서 4개가 통과했다. 실패·오류·건너뜀은 각각 0개다. 실제 0분, 반올림된 0분, 미측정의 일평균 보류를 구분했다.
- `./gradlew.bat verify --offline --console=plain`의 검증은 연결 테스트와 함께 실행했다. 종료 0, 도메인 10개와 앱 단위 테스트 5개, lint 지적 0개, APK 정책 검사를 확인했다.

## 독립 리뷰와 명세 동기화

별도 읽기 전용 리뷰에서 기존 계산·비교 조건, 조회·권한·저장·전송 경로에 영향을 주는 변경이 없음을 소스에서 확인했다. 기기 로캘에 따라 달라지는 숫자를 회귀 테스트가 고정 문자로 비교한다는 지적에 따라 기대값에 정수 형식 리소스를 적용했다. 앱 코드는 그대로 두고 API 35 연결 테스트 4개와 표준 검증을 다시 실행해 통과했다. 별도 로캘의 에뮬레이터 실행은 하지 않았다.

[F-11 승인된 동작과 검증](../../../docs/features/progress-report/spec.md#승인된-동작과-검증)에 F-11-AC-003의 표시 복구와 검증 근거를 연결했다.
