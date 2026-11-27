# Level 2 대표 변경 절차 검증

- 실행일 2026-11-27 · Windows PowerShell 5.1 · 합성 사례 1회
- 대상 [F-11 개선 과정 리포트](../../features/progress-report/spec.md)의 표시 경계와 [F-08 사용 패턴 분석](../../features/pattern-analysis/spec.md)의 집계 결과 전달 경계
- 범위 F-11의 현재 문서는 명세 초안이다. 아래 기준 개정 `r0`, 변경 개정 `r1` 및 승인자 `SIMULATED`는 이 검증을 위해 격리한 예제다. 앱 기능, 제품 명세, 개인정보 처리 및 계산 기준에 대한 실제 개발자 승인은 미실행이다.

## 변경안과 검증 범위

합성 기준 `r0`는 기간과 대상 앱이 포함된 요약을 표시한다. Standard 변경 `CHG-20261127-report-scope-help`은 요약의 집계 범위 안내를 사용자가 펼쳐 볼 수 있게 한다. 분석 계산·비교 기준, 입력 항목, 저장·전송, 건강 상태 판단, 회고 기능은 검증 범위에서 제외했다. 집계 범위는 F-08이 제공한 관찰 정보만 사용한다. 변경은 [P-001 사용자 자율성](../../product/principles.md#p-001-사용자-자율성), [P-005 설명 가능한 분석](../../product/principles.md#p-005-설명-가능한-분석), [P-008 비진단적 접근](../../product/principles.md#p-008-비진단적-접근)을 검토해 설계했다. 표시 방식이 자기 관찰에 미치는 효과는 추가 조사가 필요하다. [근거 매핑](../../research/evidence-map.md)

| 인수 조건 | 요구사항 | 합성 입력과 검증 |
| --- | --- | --- |
| F-11-AC-006 정상 | F-11-FR-004 추가 | 집계 기간과 대상 앱이 있는 20분 요약에서 안내를 접음 → 펼침 → 접음으로 전환한다. 요약을 유지하며 펼친 상태에서만 설명을 제공한다. |
| F-11-AC-007 경계 | F-11-FR-004 추가 | 실제 측정 0분 요약 및 미측정·비교 보류 요약을 각각 펼친다. 입력의 관찰 값과 보류 상태를 유지한다. |
| F-11-AC-008 예외 | F-11-FR-004 추가 | 대상 앱 정보가 빠진 요약에 펼침을 요청한다. 안내 조작을 제공하지 않고 요약을 유지한다. |

먼저 [기능 명세](../templates/feature-spec.md), [제안](../templates/change-proposal.md), [차이 명세](../templates/spec-delta.md), [설계](../templates/design.md), [작업](../templates/tasks.md) 템플릿의 구조를 사용해 임시 기준과 변경 묶음을 만든다. 변경 전후 요약 비교, 승인 없는 적용 시도, 승인 범위·개정 대조, 인수 조건 검증, 현재 명세 동기화 및 변경 이력 보관을 차례로 실행한다. 작은 문서 오탈자 수정은 별도 Quick으로 처리하고, 부분 누락일의 비교 분모 포함 기준 변경은 Full 적용과 구현 전·검증 후 승인 요구를 확인한다. [가이드](../specification-guide.md#변경-명세와-이력), [워크플로](../workflow.md)

## 실행 결과

| 단계 | 결과 |
| --- | --- |
| Standard 구현 승인 검증 | 승인 기록 없음, 승인 범위 불일치, 승인 뒤 차이 명세 개정의 3개 적용 시도가 차단됐다. 각 시도에서 구현 파일과 기준 명세의 SHA-256이 유지됐다. |
| Standard 적용 및 인수 조건 | 승인된 범위와 검토 개정이 일치한 경우에만 합성 구현을 적용했다. F-11-AC-006~008가 모두 통과했다. F-11-FR-001의 요약은 모든 사례에서 입력과 일치했다. |
| 동기화 및 보관 | 인수 조건 검증이 끝난 후 승인 범위 4개 ID를 `r1` 명세에 추가했다. 기존 기준 본문과 `r0` 증거를 보존하고, 변경 상태를 `완료 (모의)`로 기록했다. `active`에서 `archive`로 이동한 뒤 양방향 참조와 기준 파일 해시를 확인했다. |
| Quick | 별도 임시 문서의 `집개 → 집계`만 수정했다. 명세, 모의 구현 및 활성 변경 폴더 수가 유지됐다. |
| Full | 부분 누락일의 비교 분모 포함 기준 변경을 Full로 분류했다. 이 요청의 구현, 검증과 최종 승인은 미실행이다. |

아래 재현 블록을 실행해 검사 16개가 `PASS`를 반환하고 PowerShell이 종료 코드 0으로 끝난 것을 확인했다.

검증 범위는 임시 폴더의 상태 전환과 Markdown 산출물이다. 실제 기능 인수 검증, 빌드, 앱 테스트, 운영 데이터 및 실제 구현 승인은 미실행이다.

## 재현

저장소 루트에서 아래 블록을 Windows PowerShell 5.1로 실행한다. `$env:TEMP` 아래 임시 폴더의 쓰기 권한이 필요하다. 실행이 끝나면 출력된 폴더의 `changes/archive/CHG-20261127-report-scope-help/`에서 기준 개정·승인 기록·검증 증거를 열 수 있다.

<details>
<summary>PowerShell 재실행 코드</summary>

```powershell
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path -LiteralPath .).Path
$root = Join-Path ([IO.Path]::GetTempPath()) ('yeobaek-l2-' + [guid]::NewGuid())
$id = 'CHG-20261127-report-scope-help'
$active = Join-Path $root "changes/active/$id"
$archive = Join-Path $root "changes/archive/$id"
$spec = Join-Path $root 'docs/features/progress-report/spec.md'
$view = Join-Path $root 'report-view.ps1'
$proposal = Join-Path $active 'proposal.md'
$delta = Join-Path $active 'spec-delta.md'
$design = Join-Path $active 'design.md'
$tasks = Join-Path $active 'tasks.md'
$token = Join-Path $active 'simulated-approval.json'
$repoSpec = Join-Path $repo 'docs/features/progress-report/spec.md'
$scope = 'F-11-FR-004,F-11-AC-006,F-11-AC-007,F-11-AC-008'

function Save($path, $body) { [IO.File]::WriteAllText($path, $body, [Text.UTF8Encoding]::new($true)) }
function Digest($path) { (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash }
function Check($ok, $label) {
    if (-not $ok) { throw "FAIL $label" }
    Write-Output "PASS $label"
}
function ReviewKey {
    ($spec, $proposal, $delta, $design, $tasks | ForEach-Object { Digest $_ }) -join '/'
}
function Show-Report($summary, [bool]$expanded) {
    $renderer = [scriptblock]::Create([IO.File]::ReadAllText($view))
    & $renderer $summary $expanded
}
function Save-TemplateExample($name, $path, $body) {
    $template = [IO.File]::ReadAllText((Join-Path $templates $name))
    foreach ($heading in [regex]::Matches($template, '(?m)^## .+')) {
        if (-not $body.Contains($heading.Value.TrimEnd())) { throw "Missing template heading: $($heading.Value)" }
    }
    Save $path $body
}

$repoSpecHash = Digest $repoSpec
$active, (Split-Path $archive), (Split-Path $spec) | ForEach-Object {
    New-Item -ItemType Directory -Path $_ | Out-Null
}
$templates = Join-Path $repo 'docs/development/templates'

Save-TemplateExample 'feature-spec.md' $spec @'
# F-11 주간 리포트 합성 기준

- 명세 개정 `r0` · 예제 내부 모의 승인 `SIMULATED-BASELINE`, 2026-11-27
- 기준 승인 범위 `F-11-FR-001`, `F-11-AC-001`

## 목적, 범위 및 비범위

범위는 F-08이 제공한 주간 사용 요약의 표시다. 분석과 데이터 처리는 제외한다.

## 원칙과 근거

P-005의 관찰 범위 설명, P-008의 건강 상태 판단 금지. 자기 관찰에 대한 효과는 추가 연구가 필요하다.

## 요구사항

| ID | 관찰할 동작 | 상태 |
| --- | --- | --- |
| F-11-FR-001 | 제공받은 기간과 대상 앱, 사용시간과 비교 상태를 요약으로 표시한다. | r0 모의 승인 |

## 도메인 규칙 및 결과 표현

합성 집계의 관찰 값과 비교 상태를 유지한다.

## 인수 조건

| ID | 요구사항 | 전제와 기대 결과 |
| --- | --- | --- |
| F-11-AC-001 | F-11-FR-001 | 합성 집계 20분을 입력하면 기간·대상 앱과 20분 요약이 표시된다. |

## 미결정 사항

제품의 앱 UI와 데이터 정책은 합성 기준 밖이다.

## 승인 및 변경 이력

r0 · SIMULATED-BASELINE · F-11-FR-001, F-11-AC-001
'@
Save-TemplateExample 'change-proposal.md' $proposal @"
# 변경 제안

- 변경 ID $id · 상태 검토 요청 · 변경 개정 r1
- Standard · 집계 결과의 분석 기준을 유지하며 리포트 표시 동작을 추가한다.
- F-11 [합성 기준 r0](baseline-r0.md) · [현재 명세](../../../docs/features/progress-report/spec.md)

## 목적과 범위

요약을 유지하면서 사용자가 집계 범위 안내를 펼칠 수 있다. 분석·데이터 정책·회고는 범위에서 제외한다.

## 영향과 미결정 사항

F-11 표시만 변경하며 기존 F-08 결과를 사용한다. 앱 UI·접근성 설계는 별도 제품 검토 항목이다.
[차이](spec-delta.md), [설계](design.md), [작업](tasks.md)

## 승인 및 종료 기록

구현 승인 대기
"@
$requirementDelta = '| 추가 | F-11-FR-004 | 해당 없음 | 기간과 대상 앱이 있으면 접힌 집계 범위 안내를 제공한다. 조작으로 펼치거나 접으며 요약은 유지한다. | F-11-AC-006, F-11-AC-007, F-11-AC-008 |'
$acceptanceDelta = @'
| 추가 | F-11-AC-006 | F-11-FR-004 | 충분한 범위 정보 및 20분 집계 | 접음 → 펼침 → 접음으로 전환하며 요약 유지 | 정상 |
| 추가 | F-11-AC-007 | F-11-FR-004 | 실제 0분 또는 미측정·비교 보류 집계 | 펼쳐도 요약과 비교 상태 유지 | 경계 |
| 추가 | F-11-AC-008 | F-11-FR-004 | 대상 앱이 누락된 집계 | 조작 미제공, 요약 유지 | 예외 |
'@
$requirementHeader = "| 변경 | 요구사항 | 기준 | 변경 내용 | 인수 조건 |`n| --- | --- | --- | --- | --- |"
$acceptanceHeader = "| 변경 | 인수 조건 | 요구사항 | 전제 | 기대 결과 | 유형 |`n| --- | --- | --- | --- | --- | --- |"
Save-TemplateExample 'spec-delta.md' $delta @"
# 요구사항 변경 명세

$id · r1 · [제안](proposal.md) · [모의 승인 기준 r0](baseline-r0.md)

## 추가·수정·삭제

$requirementHeader
$requirementDelta

## 인수 조건의 변경

$acceptanceHeader
$acceptanceDelta

## 동기화 범위와 결정 사항

F-11 현재 명세의 위 ID만 추가한다. F-08 지표와 기존 승인 범위는 유지한다.
"@
Save-TemplateExample 'design.md' $design @'
# 기술 설계

## 구현 방향

F-11-FR-004는 표시 상태에만 적용한다. 자동 펼침 대신 사용자 조작을 사용한다. 범위 입력이 누락되면 조작을 제공하지 않는다.

## 위험과 검증

요약을 그대로 넘겨 실제 0분과 미측정·비교 보류 상태를 보존한다. F-11-AC-006~008를 검사한다.
'@
Save-TemplateExample 'tasks.md' $tasks @'
# 구현과 검증 작업

[승인과 범위](proposal.md) · [차이](spec-delta.md) · [설계](design.md)

1. 승인 범위와 문서 개정을 확인하고 합성 표시를 적용한다.
2. F-11-AC-006~008을 실행하고, 통과한 뒤 F-11 명세와 이력을 동기화한다.

## 검증 결과

미실행

## 완료 확인

동기화 대기
'@
Check (@($spec, $proposal, $delta, $design, $tasks | Where-Object { Test-Path -LiteralPath $_ }).Count -eq 5) 'five template examples created'

Save $view 'param($summary, [bool]$expanded); [pscustomobject]@{ Summary = $summary }'
$viewHash = Digest $view
$specHash = Digest $spec
$baselineText = [IO.File]::ReadAllText($spec)
Copy-Item -LiteralPath $spec -Destination (Join-Path $active 'baseline-r0.md')
$deltaText = [IO.File]::ReadAllText($delta)
$reviewKey = ReviewKey
$updatedView = @'
param($summary, [bool]$expanded)
$hasScope = [bool]($summary.Period -and $summary.Apps)
$state = 'absent'
$help = $null
if ($hasScope) {
    $state = 'collapsed'
    if ($expanded) {
        $state = 'expanded'
        $help = "집계 기간 $($summary.Period) / 대상 앱 $($summary.Apps)"
    }
}
[pscustomobject]@{ Summary = $summary; State = $state; Help = $help }
'@
function Apply-ApprovedView {
    if (-not (Test-Path -LiteralPath $token)) { return $false }
    $approval = [IO.File]::ReadAllText($token) | ConvertFrom-Json
    if ($approval.Approver -ne 'SIMULATED' -or $approval.Scope -cne $scope -or $approval.ReviewKey -cne (ReviewKey)) {
        return $false
    }
    Save $view $updatedView
    return $true
}
function Approve($approvedScope) {
    $approval = @{ Approver = 'SIMULATED'; Date = '2026-11-27'; Scope = $approvedScope; ReviewKey = $reviewKey }
    Save $token ($approval | ConvertTo-Json)
}
function Check-Rejected($label) {
    Check ((-not (Apply-ApprovedView)) -and (Digest $view) -eq $viewHash -and (Digest $spec) -eq $specHash) $label
}

$period = '2026-11-16~22'
$apps = '합성 앱 A'
$summary = [pscustomobject]@{ Period = $period; Apps = $apps; Minutes = 20; Comparison = '비교 가능' }
$baseline = Show-Report $summary $false
Check ($baseline.Summary -eq $summary -and $baseline.Summary.Minutes -eq 20 -and $baseline.Summary.Period -eq $period -and $baseline.Summary.Apps -eq $apps) 'r0 F-11-AC-001'
Check-Rejected 'missing approval'
Approve 'F-11-FR-999'
Check-Rejected 'wrong scope'
Approve $scope
Save $delta ($deltaText + "`n검토 뒤 추가한 문장")
Check-Rejected 'changed revision'
Save $delta $deltaText
Check ((Apply-ApprovedView) -and (Digest $view) -ne $viewHash -and (Digest $spec) -eq $specHash) 'approved apply; r0 still current'
Copy-Item -LiteralPath $proposal -Destination (Join-Path $active 'proposal-r1-reviewed.md')
Copy-Item -LiteralPath $tasks -Destination (Join-Path $active 'tasks-r1-reviewed.md')
$proposalText = [IO.File]::ReadAllText($proposal)
Save $proposal ($proposalText.Replace('상태 검토 요청', '상태 구현 승인 (모의)'))
Save $proposal ($proposalText.Replace('상태 검토 요청', '상태 검증 중'))

$closed = Show-Report $summary $false
$open = Show-Report $summary $true
$closedAgain = Show-Report $summary $false
Check ($closed.State -eq 'collapsed' -and $open.State -eq 'expanded' -and $open.Help -eq "집계 기간 $period / 대상 앱 $apps" -and $closedAgain.State -eq 'collapsed' -and -not $closed.Help -and -not $closedAgain.Help -and $closed.Summary -eq $baseline.Summary -and $open.Summary -eq $baseline.Summary -and $closedAgain.Summary -eq $baseline.Summary) 'F-11-AC-006'
$zero = [pscustomobject]@{ Period = $period; Apps = $apps; Minutes = 0; Measurement = '유효 측정'; Comparison = '비교 가능' }
$missing = [pscustomobject]@{ Period = $period; Apps = $apps; Minutes = $null; Measurement = '미측정'; Comparison = '비교 보류' }
$zeroView = Show-Report $zero $true
$missingView = Show-Report $missing $true
Check ($zeroView.State -eq 'expanded' -and $zeroView.Summary.Minutes -eq 0 -and $zeroView.Summary.Measurement -eq '유효 측정' -and $zeroView.Summary.Comparison -eq '비교 가능' -and $missingView.State -eq 'expanded' -and $null -eq $missingView.Summary.Minutes -and $missingView.Summary.Measurement -eq '미측정' -and $missingView.Summary.Comparison -eq '비교 보류') 'F-11-AC-007'
$noApps = [pscustomobject]@{ Period = $period; Apps = $null; Minutes = $null; Comparison = '비교 보류' }
$noScope = Show-Report $noApps $true
Check ($noScope.State -eq 'absent' -and -not $noScope.Help -and $noScope.Summary -eq $noApps) 'F-11-AC-008'

$approvedRows = @([IO.File]::ReadAllText($delta) -split '\r?\n' | Where-Object { $_.StartsWith('| 추가 |') })
$deltaIds = ($approvedRows | ForEach-Object { $_.Split('|')[2].Trim() }) -join ','
Check ($deltaIds -ceq $scope -and (Digest $spec) -eq $specHash) 'sync scope and r0 preserved through verification'
$syncedRequirement = $approvedRows[0]
$syncedAcceptance = $approvedRows[1..3] -join "`n"
Save $spec ($baselineText.Replace('명세 개정 `r0`', '명세 개정 `r1`') + @"

## r1 승인된 차이 (모의)

$requirementHeader
$syncedRequirement

$acceptanceHeader
$syncedAcceptance

[보관된 변경 제안](../../../changes/archive/$id/proposal.md)
"@)
$proposalText = [IO.File]::ReadAllText($proposal).Replace('상태 검증 중', '상태 완료 (모의)')
$proposalText = $proposalText.Replace('구현 승인 대기', "검토 요청 → 구현 승인 → 검증 중 → 완료 (모의)`n`nSIMULATED · 2026-11-27 · r1 · $scope · [검토 해시와 범위](simulated-approval.json) · [검증과 동기화](tasks.md)")
Save $proposal $proposalText
$tasksText = [IO.File]::ReadAllText($tasks).Replace('미실행', 'F-11-AC-006 정상 PASS · F-11-AC-007 경계 PASS · F-11-AC-008 예외 PASS')
Save $tasks ($tasksText.Replace('동기화 대기', "$scope · [합성 기능 명세 r1](../../../docs/features/progress-report/spec.md) · [기준 r0](baseline-r0.md)"))
Move-Item -LiteralPath $active -Destination $archive
$synced = [IO.File]::ReadAllText($spec)
Check ($synced.StartsWith($baselineText.Replace('명세 개정 `r0`', '명세 개정 `r1`')) -and $synced.Contains($syncedRequirement) -and $synced.Contains($syncedAcceptance) -and $synced.Contains("../../../changes/archive/$id/proposal.md")) 'r1 approved delta and retained baseline'
$archivedProposal = Join-Path $archive 'proposal.md'
Check ((-not (Test-Path -LiteralPath $active)) -and (Test-Path -LiteralPath $archivedProposal) -and (Digest (Join-Path $archive 'baseline-r0.md')) -eq $specHash -and [IO.File]::ReadAllText($archivedProposal).Contains('완료 (모의)') -and (Resolve-Path -LiteralPath (Join-Path $archive '../../../docs/features/progress-report/spec.md')).Path -eq $spec) 'archive, pinned r0 and return link'
$archivedKey = ('baseline-r0.md', 'proposal-r1-reviewed.md', 'spec-delta.md', 'design.md', 'tasks-r1-reviewed.md' | ForEach-Object { Digest (Join-Path $archive $_) }) -join '/'
$archivedApproval = [IO.File]::ReadAllText((Join-Path $archive 'simulated-approval.json')) | ConvertFrom-Json
Check ($archivedApproval.ReviewKey -ceq $archivedKey -and $archivedApproval.Scope -ceq $deltaIds) 'archived reviewed revision and approval'

$quick = Join-Path $root 'review-note.md'
$r1Hash = Digest $spec
$appliedViewHash = Digest $view
$typo = '리포트 집개 범위 확인'
Save $quick $typo
Check ([IO.File]::ReadAllText($quick) -eq $typo) 'Quick typo reproduced'
Save $quick ([IO.File]::ReadAllText($quick).Replace('집개', '집계'))
Check ([IO.File]::ReadAllText($quick) -eq '리포트 집계 범위 확인' -and (Digest $spec) -eq $r1Hash -and (Digest $view) -eq $appliedViewHash -and @(Get-ChildItem -LiteralPath (Split-Path $active) -Directory).Count -eq 0) 'Quick local correction'
Check ((Digest $repoSpec) -eq $repoSpecHash) 'repository F-11 spec unchanged'
Write-Output $root
```

</details>
