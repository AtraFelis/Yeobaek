# Android 13·14 사용 정보 조회 설계

[변경 제안](proposal.md) · [변경 명세](spec-delta.md) · [검증](tasks.md)

데이터 처리 경계는 [2026-11-28 개발자 결정](proposal.md#데이터-처리-결정)에 따른다. 구현 승인 상태는 [승인 및 종료 기록](proposal.md#승인-및-종료-기록)에서 확인한다.

1. Android 13 이상에서 같은 앱 선택·사용 정보 접근·조회 흐름을 제공한다. 사용자 요청 시점의 최근 최대 24시간 범위를 조회하고 요청 전후의 권한을 확인한다.
2. Android 13·14의 `queryEvents(beginTime, endTime)` 결과는 재사용하는 플랫폼 이벤트 객체 하나로 순회한다. 패키지와 시각을 먼저 검사하고, 활동 시작·종료만 `UsageEvent`로 변환한다. 이벤트 객체와 조회 결과는 해당 호출 범위에서만 참조한다. 미선택 이벤트의 활동 이름은 읽지 않으며, 이벤트를 별도 목록이나 로그에 남기지 않는다. [Android 사용 이벤트 API](https://developer.android.com/reference/android/app/usage/UsageStatsManager#queryEvents(long,long))
3. Android 15 이상은 기존 `UsageEventsQuery`에서 선택한 패키지와 이벤트 유형을 요청한다. 두 경로 모두 동일한 앱 내 필터, 기존 이벤트 집계 및 리포트를 사용한다. 조회 취소를 순회 중에 확인하고, 오류나 권한 철회는 기존 권한 처리에서 처리한다. [Android 앱 필터](https://developer.android.com/reference/android/app/usage/UsageEventsQuery.Builder#setPackageNames(java.lang.String...))

Android 13·14에서는 조회 범위에 들어온 다른 앱 이벤트를 플랫폼이 일시적으로 앱 메모리에 전달할 수 있다. 권한 안내에서 이 범위를 알리고, 조회 버튼을 누른 시점에만 플랫폼을 호출한다. 저장 위치나 네트워크·백업 경로를 추가하지 않는다. 단순 집계 조회는 기존 활동 구간 계산의 입력을 제공하지 않고 요청 기간의 경계도 달라질 수 있다. 문제가 확인되면 앱 내 필터 경로와 해당 버전의 실제 조회 화면을 함께 되돌린다. 데이터 마이그레이션은 필요 없다. [Android 집계 API](https://developer.android.com/reference/android/app/usage/UsageStatsManager#queryUsageStats(int,long,long))
