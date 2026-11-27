# 연구 근거와 기능 후보 매핑

적용 가설은 Yeobaek에서 검증할 질문이다. 근거 상태는 연구 확인 범위를 나타낸다. 원칙의 승인 상태는 [제품 원칙](../product/principles.md)에서 확인한다.

| 연구 ID | 근거 또는 연구 주제 | 기능 후보 | 제품 원칙 | 적용 가설 | 한계와 주의점 | 확인 상태 |
| --- | --- | --- | --- | --- | --- | --- |
| [R-001](behavior-change.md#r-001-실행-전-자기-개입) | 앱 실행 전 자기 개입 | [실행 전 개입](../features/pre-launch-intervention/spec.md) | P-001, P-004 | 명시적인 실행·취소 선택이 사용자의 재고를 도울 수 있는가? | 현장 대조군 부재 및 선택 편향. 온라인 실험은 영상 과제. 적정 대기 시간과 장기 효과는 미검증. | Verified |
| [R-002](problematic-use.md#r-002-한국어판-bsmas의-측정-속성) | 한국어판 BSMAS 측정 속성 | [목표 및 자기 평가](../features/goals-and-recovery-program/spec.md), [회고](../features/reflection/spec.md) | P-004, P-008 | 행동 지표와 함께 조절 경험과 생활 영향을 자발적으로 기록하는 방식이 맥락 이해에 도움이 되는가? | 대학생 편의표본과 자기보고에 한정된다. 사용시간 분류 기준, 앱 내 척도 적용, 회고 효과는 미확인. | Verified |
| [R-003](behavior-change.md#r-003-사용-제한과-단기-변화) | 사용 제한과 단기 변화 | [목표 관리](../features/goals-and-recovery-program/spec.md), [개선 과정 리포트](../features/progress-report/spec.md) | P-002, P-008 | 사용자가 자신의 작은 목표에 맞춰 생활 맥락의 변화를 확인할 수 있는가? | 특정 집단의 단기 실험. 원문은 미검토이며 제품의 효과와 공통 목표는 미검증. | Secondary summary |
| 미배정 | 자기 관찰과 비교 피드백 | [사용 패턴 분석](../features/pattern-analysis/spec.md), [인사이트](../features/personalized-insights/spec.md) | P-003, P-004, P-005 | 비교 기간과 기록 범위를 보여주면 사용자가 패턴을 더 정확히 이해할 수 있는가? | 데이터 부족과 오해 가능성, 기록 부담의 검토가 필요하다. | Needs research |
| 미배정 | 습관과 맥락, 대체 행동 | [감정 및 상황 기록](../features/context-and-emotion-log/spec.md), [대체 행동](../features/alternative-actions/spec.md) | P-001, P-004 | 맥락 기록이 사용자에게 맞는 대체 활동을 고르는 데 도움이 되는가? | 감정과 행동의 동시 관찰만으로 인과는 확인할 수 없다. | Needs research |
| 미배정 | 행동 계획, 회고와 사용자 자율성 | [사용 중 개입](../features/in-session-intervention/spec.md), [목표 관리](../features/goals-and-recovery-program/spec.md), [회고](../features/reflection/spec.md) | P-001, P-002, P-003 | 사용자가 정한 계획과 이후 회고가 목표 조정에 도움이 되는가? | 알림, 회고, 목표 조정 각각의 효과와 부담은 미검증이다. | Needs research |

생성형 AI의 추가 효용과 개인정보 처리 방식은 미결정이다. [AI 회고 후보](../features/ai-assisted-reflection/spec.md), [제품 비전의 미결정 사항](../product/vision.md#미결정-사항)
