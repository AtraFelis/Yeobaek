---
name: yeobaek-bugfix
description: Reproduces, diagnoses, fixes, and verifies Yeobaek defects against approved specifications or established behavior.
---

# Yeobaek 버그 수정

1. 보고된 동작, 승인된 기대 동작과 그 근거를 확인한다. 국소적으로 기존 기준을 복구할 때는 Quick을 사용한다. 사용자 동작 또는 정책이 달라져야 하면 [워크플로](../../../docs/development/workflow.md)에서 흐름을 다시 선택한다.
2. 동일 입력과 환경에서 실패하는 회귀 검사나 재현 절차를 확보한다. 실제 행동 기록이 필요 없는 합성 입력을 우선 사용한다. 재현이 안 되면 조건과 한계를 남기고 성공으로 처리하지 않는다.
3. 기대값과 실제값을 기록하고 원인 경로를 좁힌다. 기존 요구사항을 회복하는 데 필요한 최소 범위를 수정한다.
4. 같은 재현 검사로 수정 전후를 비교하고 관련 회귀와 [표준 검증](../../../docs/development/verification.md)을 실행한다. 작업 기록에 기준 개정, 명령·환경·종료 상태, 미실행 항목을 남긴다. 실제 동작 설명과 근거의 링크는 필요한 경우 갱신한다.
