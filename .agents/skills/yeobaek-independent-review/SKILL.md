---
name: yeobaek-independent-review
description: Independently reviews Yeobaek changes against approved requirements, product principles, privacy constraints, and verification evidence.
---

# Yeobaek 독립 리뷰

1. 별도 세션에서 기준 커밋과 검토할 개정을 확인한다. [변경 기록](../../../changes/README.md)에서 승인 범위, 요구사항과 인수 조건을 읽고 직접 코드를 조사한다.
2. 실제 변경이 승인 범위와 일치하는지 확인한다. [제품 원칙](../../../docs/product/principles.md)에 따라 출처, 관찰 범위, 0분·미측정·부분 누락의 표현과 데이터의 수집·저장·로그·전송 경로를 영향에 맞게 검토한다.
3. 인수 조건별 테스트가 실패 사례를 구분하는지 확인한다. 필요한 검사는 독립적으로 재실행하고, 실행하지 못한 검사는 별도 기록한다.
4. 코드와 명세는 읽기 전용으로 검토한다. 발견 사항마다 심각도, 파일·줄, 요구사항 또는 원칙, 재현 근거와 필요한 수정 범위를 보고한다. 발견 사항이 없으면 검토 근거와 남은 위험을 기록한다. 해결한 문제는 새 개정에서 재확인한다.
