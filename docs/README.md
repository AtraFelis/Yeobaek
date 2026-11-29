# 문제적 소셜미디어 사용 개선 애플리케이션

- [제품 비전과 미결정 사항](product/vision.md), [제품 원칙](product/principles.md), [도메인 용어](product/glossary.md)
- [연구 근거 인덱스](research/README.md), [기능과 원칙의 근거 매핑](research/evidence-map.md)
- [에이전트 작업 지침](../AGENTS.md), [Level 1 평가 기록](development/assessments/level-1-baseline.md)
- [기능 명세와 변경 관리](development/specification-guide.md), [적응형 개발 워크플로](development/workflow.md), [변경 기록](../changes/README.md)
- [Level 2 자체 평가](development/assessments/level-2-baseline.md), [Level 2 독립 검증](development/assessments/level-2-independent-review.md)
- [Level 3 독립 검증 및 최종 승인](development/assessments/level-3-independent-review.md)
- [Level 4 독립 검증](development/assessments/level-4-independent-review.md)

## 서비스 목표

Problematic Social Media Use(PSMU, 문제적 소셜미디어 사용)를 경험하는 사용자가 자신의 행동을 이해하고, 사용 충동과 사용 시간을 조절하며, 점진적으로 일상생활에 대한 통제력을 회복하도록 돕는다.

사용 시간뿐 아니라 사용 의도, 감정, 상황, 계획 준수 여부, 수면·학습·업무에 미치는 영향 등을 관찰한다. 분석 결과를 사용자가 이해할 수 있는 인사이트로 제공하고, 사용자의 선택을 개선 계획과 연결한다.

기능 문서에는 논의한 기획과 일부 기능의 명세 초안이 담겨 있다. 예시 수치, 단계 구성, 화면 문구, 권장 개입 시간은 향후 검토와 사용자 테스트를 통해 조정할 수 있다.

## 핵심 서비스 흐름

```mermaid
flowchart TD
    A["사용 행동 수집"] --> B["사용 패턴 분석"]
    B --> C["인사이트 제공"]
    C --> D["회고 및 목표 설정"]
    D --> E["사용 행동 개입"]
    E --> F["실천 결과 기록"]
    F --> B
```

## 기능별 문서

[기능 문서 인덱스](features/README.md)에서 기능별 명세, 문서 상태와 의존성을 확인할 수 있다.

## 화면 구성 제안

| 화면 | 제공 정보 및 행동 |
|---|---|
| 홈 | 오늘의 목표, 주요 인사이트 1~3개, 실천할 행동, 간단한 현황 |
| 분석 | 앱별 통계, 시간대별 히트맵, 감정별 분석, 행동 타임라인 |
| 개선 계획 | 목표 설정, 개입 설정, 취약 시간대 관리, 대체 행동 |
| 회고 | 주간 분석, 자기 성찰 질문, 다음 기간의 개선 계획 |
| 개선 과정 | 장기 추세, 자기 조절의 변화, 목표 기록, 성취 |

실행 전·사용 중 개입 화면은 사용자의 현재 행동과 연결되는 별도의 짧은 상호작용으로 제공한다.

## 설계 원칙

- 사용자가 개입 강도와 개선 목표를 직접 선택할 수 있게 한다.
- 사용량 변화와 함께 자기 조절 행동 및 일상생활에 미치는 영향을 보여준다.
- 감정이나 사용 동기의 원인은 사용자의 기록과 회고를 통해 확인한다.
- 분석 결과는 비교 기간, 관찰 횟수, 계산 기준과 함께 제공한다.
- 기록이 적거나 누락된 경우 데이터가 충분하지 않음을 표시한다.
- 핵심 분석과 회고는 규칙과 통계를 이용하여 동작할 수 있게 설계한다. AI 기능은 선택 가능한 확장 기능으로 고려한다.
