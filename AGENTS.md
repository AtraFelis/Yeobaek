# Yeobaek 작업 지침

Yeobaek은 SNS 사용을 조절하기 어렵다고 느끼는 사람이 자신의 사용 맥락을 이해하고, 스스로 선택한 목표를 통해 점진적인 변화를 시도하도록 돕는다.

## 먼저 읽을 문서

- [제품 비전](docs/product/vision.md)에서 목표, 비목표, 제품 결정 상태를 확인한다.
- [제품 원칙](docs/product/principles.md)과 [도메인 용어](docs/product/glossary.md)에서 설계 판단 기준과 용어를 확인한다.
- [기능 문서 인덱스](docs/features/README.md#기능별-문서)에서 관련 기획 초안, 의존성, 검토 항목을 찾는다.
- [연구 인덱스](docs/research/README.md)와 [근거 매핑](docs/research/evidence-map.md)에서 연구 확인 상태와 기능 적용 가설을 확인한다.
- 명세 작성이나 변경에는 [기능 명세와 변경 관리 가이드](docs/development/specification-guide.md)와 [적응형 개발 워크플로](docs/development/workflow.md)를 사용하고, 진행 중인 변경과 보관 이력은 [변경 기록](changes/README.md)에서 찾는다.
- 개발 성숙도 평가에는 [평가 기준](docs/development/ai-native-sdlc-maturity-rubric.md), [Level 1 평가 기록](docs/development/assessments/level-1-baseline.md), [Level 2 독립 검증](docs/development/assessments/level-2-independent-review.md), [Level 3 독립 검증 및 최종 승인](docs/development/assessments/level-3-independent-review.md)을 사용한다.

## 작업 원칙

- 현재 Git 상태와 대상 경로의 하위 지침을 확인한다. 위 지도에서 작업에 직접 관련된 부분을 읽고 의존성이 있을 때 참조 범위를 넓힌다. 파일과 도구의 실제 경로를 확인한 뒤 안내한다.
- 기능을 구현하기 전에 관련 제품 원칙과 기능 명세를 확인한다. 기획 초안, 예시 수치, 구현 예시에는 승인 상태를 표시하고, 승인된 요구사항이나 현재 동작이 필요하면 해당 근거를 확인한다.
- 기존에 확인된 개발자 결정을 우선한다. 확인되지 않은 연구·제품 정책·스택·기능 동작은 미확인 또는 제안으로 표시하고, 충돌하는 문서와 결정이 필요한 항목을 기록한다.
- 중요한 아키텍처, 개인정보 처리, 제품 원칙, 핵심 분석 기준을 바꾸기 전에 개발자 승인을 받는다.
- 승인을 요청할 때는 개발자가 판단할 항목과 이유를 먼저 설명한다. 결정과 실행 승인을 구분하고, 명시적으로 승인된 범위에서 진행한다. [개발자 의사결정 검토](docs/development/workflow.md#개발자-의사결정-검토)
- 사용시간은 관찰 지표로 다룬다. 사용량만으로 문제적 사용이나 건강 상태를 판단하는 제안은 제품의 비목표로 기록한다. 미측정, 누락, 실제 0을 구분하고 관찰·자기보고·추론의 출처를 표시한다.
- 실제 사용자 행동 기록, 회고 내용, 자격 증명을 문서나 예제에 복사하지 않는다. 검증 결과에는 실행한 검사와 그 결과를 기록하고, 실행하지 않은 항목은 미실행으로 표시한다.

## 코드 검증

- 저장소 루트에서 Windows는 `./gradlew.bat verify`, Linux와 macOS는 `./gradlew verify`를 실행한다.
- SDK 준비, 개별 빌드·JUnit·lint 명령, APK 정책 검사와 격리 에뮬레이터 절차는 [검증 가이드](docs/development/verification.md)에서 확인한다.

## 작업별 스킬

- 신규 기능이나 사용자 동작 변경에는 [기능 개발](.agents/skills/yeobaek-feature/SKILL.md)을 사용한다.
- 현재 동작이 승인된 기준과 다르면 [버그 수정](.agents/skills/yeobaek-bugfix/SKILL.md)을 사용한다.
- 구현이나 명세를 별도로 검토할 때는 [독립 리뷰](.agents/skills/yeobaek-independent-review/SKILL.md)를 사용한다.

## Communication Guidelines

- 개발자 대상 응답은 명확하고 자연스러운 문체로 작성한다.
- 핵심 결론을 먼저 전달하고 필요한 근거를 단계적으로 설명한다.
- 특정 기술적 배경이나 사전 지식을 임의로 가정하지 않는다.
- 불필요한 영어 병기, 번역투, 반복 표현 및 형식적인 서론과 결론을 피한다.
- 전문 용어의 정확성을 유지하고 필요한 경우 의미를 설명한다.
- 설명의 깊이와 분량은 작업의 복잡도 및 개발자의 이해도에 맞춰 조절한다.
- 간결함을 위해 중요한 기술적 의미, 제약 또는 위험을 생략하지 않는다.
- 개발자 대상 장문의 한국어 설명이나 공개용 문서에서 가독성 개선이 필요한 경우에만 humanize-korean 스킬을 선택적으로 활용한다.
- 기술 명세, 요구사항, 인수 조건, 코드 및 검증 증거에는 자동 윤문을 적용하지 않는다.
