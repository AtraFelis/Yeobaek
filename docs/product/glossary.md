# 도메인 용어

기획 문서에서 사용하는 제품 용어다. 수집과 계산에 관한 구현 기준은 [제품 비전의 미결정 사항](vision.md#미결정-사항)에서 관리한다.

| 용어 | 제품 내 의미 | 구분 및 근거 |
| --- | --- | --- |
| 문제적 SNS 사용 (Problematic Social Media Use, PSMU) | 사용을 조절하기 어렵고 반복되는 사용이 일상에 부정적인 영향을 주는 경험을 살피는 제품의 문제 범위. | 장시간 사용은 사용량에 관한 관찰이다. 진단명이나 적용 임계값으로 사용하지 않는다. [연구](../research/problematic-use.md) |
| SNS 사용시간 (Social Media Use Duration) | 관리 대상 앱에서 유효하게 측정된 사용 지속 시간. | 경과 시간, 실행 횟수, 사용 조절 체감과 별개다. 측정 가능 상태와 일 경계·시간대 기준은 미결정이다. [사용 기록](../features/usage-tracking/spec.md) |
| 사용 세션 (Use Session) | 한 관리 대상 앱의 실제 사용 시작부터 종료까지의 관찰 단위. | 실행을 취소한 시도에는 실제 사용 세션이 생기지 않는다. 백그라운드 전환, 연속 사용 묶음과 시작·종료 이벤트 기준은 미결정이다. [사용 기록](../features/usage-tracking/spec.md) |
| 사용 빈도 (Use Frequency) | 명시된 기간과 범위에서 발생한 사용 이벤트 횟수. | 실행 시도 횟수, 실제 실행 횟수, 세션 수는 별도 집계할 수 있다. 지표별 기준 이벤트와 중복 처리 방식은 미결정이다. [사용 기록](../features/usage-tracking/spec.md), [실행 전 개입](../features/pre-launch-intervention/spec.md) |
| 의도적 사용 (Intentional Use) | 사용자가 인식하고 선택한 목적이나 계획에 따른 사용. | 목적에 맞는 휴식이나 즐거움도 포함할 수 있다. 목적 미응답은 정보가 없는 상태다. [실행 전 개입](../features/pre-launch-intervention/spec.md) |
| 습관적 사용 (Habitual Use) | 특정 상황에서 반복적으로 또는 충분한 숙고 없이 이뤄지는 사용. | 반복 빈도는 탐색 단서다. 사용자의 인식과 조절 경험을 확인한다. [감정 및 상황 기록](../features/context-and-emotion-log/spec.md) |
| 사용 조절의 어려움 (Difficulty Regulating Use) | 사용자가 의도한 시작·종료·계획과 실제 행동을 조율하는 데 겪는 어려움. | 계획 초과는 관찰 신호이며, 어려움의 체감은 자기보고로 확인한다. [사용 중 개입](../features/in-session-intervention/spec.md), [회고](../features/reflection/spec.md) |
| 유발 요인 (Trigger) | 사용 충동이나 행동을 촉발했다고 사용자가 지목하거나 추가로 탐색 중인 단서. | 같은 시간대나 감정이 반복되어도 인과관계는 별도 근거가 필요하다. [감정 및 상황 기록](../features/context-and-emotion-log/spec.md) |
| 사용 맥락 (Context) | 시간대, 활동, 감정, 목적 등 사용을 둘러싼 정보. | 시스템이 기록한 시간대와 사용자가 설명한 감정·목적의 출처를 구분한다. [감정 및 상황 기록](../features/context-and-emotion-log/spec.md) |
| 자기 관찰 (Self-monitoring) | 사용자가 사용과 관련된 기록을 남기거나 자신의 기록을 확인하는 행동. | 자동 수집은 관찰 자료를 만드는 과정이다. [사용 패턴 분석](../features/pattern-analysis/spec.md) |
| 회고 (Reflection) | 일정 기간의 행동, 어려움과 도움이 된 방법을 돌아보고 다음 선택을 검토하는 과정. | 리포트는 관찰 결과를 제공하며, 회고에는 사용자의 해석과 선택이 포함된다. [회고](../features/reflection/spec.md) |
| 행동 개입 (Intervention) | 사용자에게 행동을 재고하거나 조정할 기회를 제공하는 안내, 대기 또는 사용자가 설정한 제약. | 적용 가능 범위와 강도는 미결정이다. [실행 전 개입](../features/pre-launch-intervention/spec.md), [집중 모드](../features/vulnerable-periods-and-focus/spec.md) |
| 분석 결과 (Insight) | 관찰한 패턴과 그 근거를 사용자가 이해하고 다음 행동을 고를 수 있도록 설명한 결과. | 원인 가설은 표시하고 비교 기간과 데이터 충분성을 밝힌다. [개인화된 인사이트](../features/personalized-insights/spec.md) |
| 목표 (Goal) | 사용자가 선택한 행동 또는 실천 기준. | 시스템 제안은 사용자가 선택하기 전까지 목표 후보다. [목표 관리](../features/goals-and-recovery-program/spec.md) |
| 비교 기준 (Baseline) | 변화를 해석하기 위해 정한 이전 기간, 개인의 평소 사용량 또는 참조값. | 제품 목표와 다른 개념이다. 비교 범위, 유효 일수 기준, 기준 기간은 미결정이다. [분석](../features/pattern-analysis/spec.md), [인사이트](../features/personalized-insights/spec.md) |
| 미측정 데이터 (Unmeasured Data) | 해당 기간이나 항목을 관찰하지 못한 상태. 예를 들어 권한이 해제된 날의 사용시간. | 사용 여부를 알 수 없다. [사용 패턴 분석](../features/pattern-analysis/spec.md) |
| 누락·미기록 데이터 (Missing Data) | 기대한 기록 중 일부가 없거나 선택 항목이 입력되지 않은 상태. 예를 들어 유효한 세션에 감정 답변이 없는 경우. | 누락 이유와 남은 유효 기록을 구분한다. 미응답을 중립 감정이나 사용 목적 없음으로 해석하지 않는다. [감정 및 상황 기록](../features/context-and-emotion-log/spec.md) |
| 실제 0분 (Observed Zero Minutes) | 명시된 대상·기간을 유효하게 측정했고 기록된 사용이 0분인 경우. | 미측정·부분 누락에는 0분을 대입하지 않는다. 완전한 측정으로 인정할 조건은 미결정이다. [사용 패턴 분석](../features/pattern-analysis/spec.md) |
| 관찰 사실 (Observation) | 유효한 기록이나 재현 가능한 집계에서 확인한 값. 예를 들어 특정 기간의 평균 사용시간 증가. | 집계 범위와 한계를 함께 제시한다. [개인화된 인사이트](../features/personalized-insights/spec.md) |
| 사용자 자기보고 (Self-report) | 사용자가 자신의 목적, 감정, 상황, 조절의 어려움을 직접 설명한 내용. | 행동 로그와 출처가 다르다. 사용자의 인식으로 표시한다. [감정 및 상황 기록](../features/context-and-emotion-log/spec.md), [회고](../features/reflection/spec.md) |
| 시스템 추론 (System Inference) | 관찰 사실과 자기보고로부터 제안한 가능한 해석. | 스트레스가 기록된 세션이 길었다는 집계는 관찰이고, 스트레스가 사용을 촉발했을 가능성은 추론이다. [개인화된 인사이트](../features/personalized-insights/spec.md) |
