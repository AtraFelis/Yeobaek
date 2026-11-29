---
name: yeobaek-feature
description: Guides Yeobaek feature development and user-facing behavior changes through specification, approval, implementation, verification, and session handoff.
---

# Yeobaek 기능 개발

1. 기능 인덱스에서 기준 명세와 승인 개정을 찾고 현재 동작을 대조한다. 신규 기능은 최초 명세를 작성하고, 부분 승인 범위의 변경은 Delta Spec으로 연결한다. [명세 가이드](../../../docs/development/specification-guide.md)
2. [워크플로](../../../docs/development/workflow.md)에서 Standard 또는 Full을 선택한다. 변경 제안과 작업 기록에 요구사항·인수 조건·검증 방법을 연결한다. 개발자에게 결정과 영향부터 설명하고 명시적 구현 승인을 범위와 함께 남긴다.
3. 승인된 범위만 구현하고 인수 조건과 회귀 검사를 실행한다. 범위가 달라지면 해당 부분의 승인을 다시 받는다. [검증 가이드](../../../docs/development/verification.md)
4. 세션을 넘길 때는 기존 `tasks.md`에 기준 커밋, 브랜치 또는 체크포인트, 승인 개정·범위 링크, 완료 작업, 다음 작업, 실행한 검증과 남은 검증을 기록한다. 새 세션은 변경 ID로 기록을 찾고 Git 상태와 승인 범위를 대조한 뒤 이어서 작업한다. 불일치는 해결하거나 보고한 뒤 진행한다.
5. [독립 리뷰](../yeobaek-independent-review/SKILL.md) 결과와 검증 근거를 남긴다. 해당 흐름의 완료 조건과 필요한 승인을 확인하고, 승인·검증된 동작을 명세에 동기화한 뒤 변경 기록을 보관한다. [변경 이력](../../../changes/README.md)
