# Planner UX 및 기능 개선 계획안

> **상태 안내**: 본 문서의 UX/4탭 IA·데이터 개편 과제(`IMP-01`~`IMP-14`)는 이후 구현 완료되었으며, 후속 안정화·보안·품질 개선 과제는 [추가_개선_계획안.md](./추가_개선_계획안.md)(`ADD-01`~`ADD-16`)에서 관리합니다.  
> **문서 성격**: 사용자 관점 사용성·편의성 및 목표 달성 지원 강화를 위한 UX·화면(IA)·데이터 구조 전면 개편 계획안 (의사결정 및 차기 구현 스프린트 착수 기준 문서)  
> **작성 기준**: `c:\Users\kyung\project\planner` 실제 소스 코드(`:app`, `:wear`), Room v14 스키마, Firestore 보안 규칙, 테스트 스위트 및 기존 문서 정밀 분석 기반  
> **비구현 원칙**: 본 작업은 계획안 작성만 수행하며, 기존 Android/Wear 앱 소스 코드, 빌드 설정, 리소스, 보안 규칙, 테스트 및 기존 문서는 일체 수정하지 않음

---

## 1. 문서 개요 및 의사결정 요약 (Executive Summary)

### 1.1 목적 및 범위
본 문서는 개인 목표 설정 및 시간 관리 Android 앱 **Planner**(`com.planner.tracker` 및 Wear OS 컴패니언 `com.planner.tracker.wear`)의 현재 구현 상태를 코드 수준에서 정밀 진단하고, **사용자의 일상적 기록 마찰을 최소화**하는 동시에 **설정한 목표가 실제 행동·달성·회고로 이어지도록** 화면 구조(IA), 핵심 사용자 여정(UX Flow), 데이터 모델, 동기화 아키텍처를 전면 재설계하는 실행 계획안이다.

- **포함 범위**: 현황 문제 진단, UX 원칙 및 목표 달성 프레임워크, 4탭 코어 IA 및 5대 사용자 여정 재설계, Room v15+ 및 Firestore/DataStore/Wear/Backup 데이터·동기화 아키텍처 재설계, 14개 상세 개선 과제(`IMP-01`~`IMP-14`), 4단계 개편 로드맵 및 의사결정 매트릭스.
- **제외 범위**: 실제 Kotlin/XML/Firestore Rules 코드 구현, 리팩토링 실행, 기존 문서(`README.md`, `docs/개선_제안서.md`) 직접 편집.

### 1.2 기존 문서(`README.md`, `docs/개선_제안서.md`)와의 관계 및 본 문서의 위상

| 기존 문서 | 문서 내용 및 현재 시점 유효성 | 본 계획안과의 관계 |
|---|---|---|
| `README.md` | 초기 3탭 MVP(기록/통계/목표, 고정 6개 카테고리, FAB 입력, 다크 전용 테마) 기준 설명. 현재 코드(`MainActivity.kt` 5탭, Room v14, Wear OS, 지도, 공유 등)와 심각하게 괴리됨 | 본 문서 작성 시 기존 파일은 수정하지 않으며, 현황 진단 시 실제 코드 기준으로 현행화 대상임을 명시함 |
| `docs/개선_제안서.md` (`2026-07-11`, `v0.0.1.1`) | 7단계 기능 추가 목록 제안서. 이 중 상당수 항목(`AppDatabase` v14, `Template`, `StatsScreen` `SwipeToDismissBox`+Undo, `MonthlyCumulativeLineChart`/`HeatmapCalendar`, `firestore.rules`, `WearApp`/`ActivityTileService`/`TodayTimeComplicationService`, `shortcuts.xml`, Release `isMinifyEnabled = true`)은 **이미 구현 완료**됨. 그러나 "기능 추가" 위주라 UX 과밀, 목표 달성 루프 단절, 단위/기간 계산 왜곡 등 구조적 결함은 미해결 상태임 | **본 계획안(`UX_기능_개선_계획안.md`)이 `docs/개선_제안서.md`를 전면 대체(Supersede)·고도화**하며, 단순 기능 나열이 아닌 사용자 여정·IA·데이터 모델 통합 개편 청사진 역할을 수행함 |

### 1.3 핵심 개편 방향 4대 축
1. **목표-계획-실행-회고(Plan–Do–Review) 폐쇄 루프 구축**: 사후 시간 기록만 있던 구조에서 `Goal`(목표) → `PlanItem`(오늘/이번 주 실행 계획) → `Entry`(실행 기록/타이머) → `Reflection`(주간·월간 회고 및 페이스 보정)으로 연결되는 완결형 목표 달성 루프를 확립한다.
2. **1~2탭 내 기록·타이머 진입(Zero-Friction Capture) 및 오작동 제거**: 과밀한 `MainScreen`을 '오늘의 계획 + 상시 미니 타이머 + 당일 타임라인 + 2단계 바텀시트 입력'으로 분리하고, 타이머 일시정지, 1분 미만 초단위 보존(`durationSeconds`), 자정 넘김 기간 입력, 템플릿 위치 좌표 적용을 지원한다.
3. **신뢰할 수 있는 다차원 진행률·통계·지도·Wear·위젯 통합 경험**: 기간(`DAILY`/`WEEKLY`/`MONTHLY`/`CUSTOM`)·단위(`DURATION`/`COUNT`) 불일치 및 Map 키 충돌을 제거하고, 시간/횟수 혼합 차트·12시간 시계(`DailyClockView`)·히트맵 월 기준 버그·Wear 자정 경계 스테일 데이터·위젯 가짜 진행률을 일괄 정상화한다.
4. **지속 가능한 동기부여(페이스·스트릭 보호·그룹 목표 공유)**: 실시간 페이스 진단("오늘 N분 필요"), 정확 시각 기반 리마인더, 스트릭 보호 알림, 그룹 피드 이모지 반응 UI 및 그룹 목표 챌린지를 통해 장기 리텐션과 달성률을 끌어올린다.

### 1.4 의사결정 요약표 (Decision Snapshot)

| 의사결정 영역 | 현재(AS-IS) | 권고안(TO-BE) | 트레이드오프 / 검토 포인트 | 승인 필요 사항 |
|---|---|---|---|---|
| **앱 정보 구조(IA)** | 5탭(`기록`/`통계`/`지도`/`목표`/`공유`) + 상단 다이얼로그 설정 | **4탭 코어(`오늘`/`목표`/`인사이트[장소 포함]`/`함께`)** + 전용 **설정 화면** + **바텀시트 입력** | 기존 `지도` 단독 탭이 `인사이트` 하위 탭/전환 뷰로 이동하나, 하단 내비게이션 인지 부하 감소 및 '오늘 계획+실행' 집중도 대폭 향상 | 4탭 재편 및 `지도`의 `인사이트` 통합 수용 여부 |
| **네비게이션 아키텍처** | `MainActivity.kt` 내 `selectedTab: Int` 수동 분기 (`navigation-compose` 미사용) | 선언된 `navigation-compose:2.7.6` 활성화 + 표준 딥링크(`planner://...`) 및 백스택 관리 | 초기 라우팅 마이그레이션 공수 발생하나, 위젯·앱 바로가기·알림·목표→실행 딥링크 일괄 해결 | `Navigation Compose` 전환 및 딥링크 URI 규격 승인 |
| **데이터 모델(Room v15+)** | `Entry.minutes`(정수), `Goal`과 `Entry` 직접 FK 없음, 계획/회고 모델 없음 | `Goal` 재설계 + `PlanItem`·`Reflection`·`ActiveTimerState` 신설 + `Entry` 확장(`goalId`, `planItemId`, `durationSeconds`, `updatedAt`) | Room 마이그레이션(`v14→v15`) 및 `tests/date-index.mjs`·`BackupCodec` v3 동반 정비 필요. 대신 1분 미만 손실 방지 및 계획 대 실행 비교 가능 | Room v15 스키마 확장 및 `SUM(durationSeconds)` 집계 정책 승인 |
| **목표 진행률 계산** | `monthlyStats` 분(minute)만 `goal.category` 키로 매핑(일간/주간/횟수 왜곡) | **Phase 0 즉시 핫픽스** 후 Phase 1에서 `goalId` 직접 연결 + 카테고리·기간 범위 병행 집계 | 기존 `Goal` 데이터가 `goalId` 없는 경우에도 카테고리+기간 규칙으로 하위 호환 유지 | Phase 0 선행 핫픽스 착수 승인 |
| **설정 영속화** | `isDarkMode` `rememberSaveable` 휘발 + SharedPreferences 3곳 분산 | Jetpack `DataStore` 기반 `UserPreferences` 통합 영속화 | 기존 `planner_settings`/`gps_prefs`/`calendar_prefs` 1회 이관 로직 필요 | `DataStore` 표준화 및 설정 전용 화면 분리 승인 |
| **소셜 & 클라우드 동기화** | `SharedEntry`에 `entryType`/`count` 누락, 반응 UI 부재, `CloudService.writeEntry` 업데이트 시 `locationName` 누락, FCM 2개 중복 | `SharedEntry` 확장 + `firestore.rules` allowlist 및 `/groups/{groupId}/goals` 추가 후 `CloudService.writeEntry`(`locationName` 포함) 반영 + `PlannerFirebaseMessagingService` 단일화 | 클라이언트 배포 전 Firestore 규칙(`firestore.rules`) 및 `tests/firestore.mjs` 선행 배포·검증 필수 (Phase 3 일괄 적용) | 그룹 목표 공유 범위 및 Firestore 규칙 개정 승인 |

---

## 2. 현황 진단: 실제 구현 분석 기반 핵심 문제

### 2.1 현재 구현 인벤토리 요약

| 모듈 / 영역 | 실제 구현 현황 (코드 검증 기준) | 주요 파일 / 심볼 |
|---|---|---|
| **`:app` 내비게이션 & 화면** | `MainActivity.kt` 내 `selectedTab` 정수 기반 5탭 (`기록`, `통계`, `지도`, `목표`, `공유`) + 9개 전역/로컬 다이얼로그 (`SettingsDialog`, `CategoryManageDialog`, `CalendarSettingsDialog`, `DatePickerDialogScreen`, `EntryEditDialog`, `EntryDeleteConfirmDialog`, `TemplateDialog`, `PhotoActionDialog`, `TimePickerDialogScreen`). `app/build.gradle.kts`에 `navigation-compose:2.7.6` 선언되어 있으나 미사용 | `MainActivity.kt` (`PlannerUI`, `navItems`), `MainScreen.kt`, `StatsScreen.kt`, `MapScreen.kt`, `GoalsScreen.kt`, `ShareScreen.kt` |
| **`:app` 상태관리 & 도메인** | Hilt/DI 미사용. `PlannerViewModel`(1,004줄 단일 클래스)과 `ExportViewModel`이 `AppDatabase.getInstance(application)` 직접 생성. 연속일 계산 유틸 `Streaks` | `PlannerApp.kt`, `PlannerViewModel.kt`, `ExportViewModel.kt`, `Streaks.kt` |
| **`:app` 데이터 & 백업** | Room `AppDatabase` v14 (`Entry`, `Goal`, `CategoryEntity`, `Template`, `PendingDelete`). JSON 백업 `BackupCodec`(v1/v2), CSV 내보내기 `CsvExport` 및 미사용 중복 `CsvExporter` | `AppDatabase.kt`, `Entry.kt`, `Goal.kt`, `CategoryEntity.kt`, `Template.kt`, `EntryDao.kt`, `BackupCodec.kt`, `CsvExport.kt`, `CsvExporter.kt` |
| **`:app` 서비스·위젯·바로가기** | 포그라운드 타이머 `TrackerService` (`timer_alarm`/`tracking_channel`), 24h 주기 `InactivityCheckWorker`, 홈 위젯 `GoalWidgetProvider`, 바로가기 3종 `shortcuts.xml`, FCM 서비스 **2개** 중복 등록 | `TrackerService.kt`, `InactivityCheckWorker.kt`, `GoalWidgetProvider.kt`, `shortcuts.xml`, `AndroidManifest.xml`, `PlannerFirebaseMessagingService.kt`, `FcmService.kt` |
| **`:app` 클라우드 & 외부 연동** | Firebase Auth/Firestore/Storage/Crashlytics/Analytics (`CloudService`), Google 로컬 캘린더 동기화(`CalendarSyncManager`), OSM 지도(`osmdroid-android:6.1.18`, `LocationHelper`) | `CloudService.kt`, `firestore.rules`, `CalendarSyncManager.kt`, `LocationHelper.kt` |
| **`:wear` 모듈** | Compose Wear UI (`SwipeDismissableNavHost`: `main`, `select_category/{action}`, `config_timer/...`, `quick_log/...`), Tile(`ActivityTileService`), Complication(`TodayTimeComplicationService`), DataLayer 양방향 서비스 | `WearMainActivity.kt`, `WearApp.kt`, `WearViewModel.kt`, `wear/.../WearService.kt`, `app/.../WearService.kt`, `WearDataManager.kt` |
| **테스트 스위트** | JVM 단위 테스트(`PlannerCoreTest.kt`, `BackupCodecTest.kt`), Node 테스트(`tests/firestore.mjs` 에뮬레이터 보안 규칙, `tests/date-index.mjs` SQLite 인덱스·쿼리 플랜 검증) | `PlannerCoreTest.kt`, `BackupCodecTest.kt`, `tests/firestore.mjs`, `tests/date-index.mjs` |

---

### 2.2 사용성·편의성 저해 요소 (Usability Blockers)

| 번호 | 문제 항목 | 증상 (Symptom) | 사용자 영향 (User Impact) | 실제 코드/화면 근거 (Evidence) |
|---|---|---|---|---|
| **U-01** | **온보딩 부재 및 첫 실행 권한 일괄 요청** | 첫 실행 즉시 맥락 설명 없이 알림·캘린더 읽기/쓰기·위치(정밀/대략) 5개 권한 팝업을 연달아 요청하며, 첫 목표·카테고리 설정 온보딩이 없음 | 사용 이유를 이해하지 못한 사용자가 권한을 일괄 거부하여 향후 GPS 지도·캘린더·알림 기능이 비활성 상태로 고착됨 | `MainActivity.kt:97-106` (`startupPermissionLauncher.launch(permissionsToRequest)`) |
| **U-02** | **테마 설정 휘발 및 설정 분산** | 다크/라이트 모드 토글이 메모리(`rememberSaveable`)에만 저장되어 앱 재실행 시 항상 다크 모드로 초기화됨. 위치·캘린더·리마인더·카테고리·백업 설정이 여러 다이얼로그에 흩어짐 | 라이트 모드 선호 사용자가 매번 설정을 다시 바꿔야 하며, 원하는 설정을 찾기 어려움 | `MainActivity.kt:109` (`var isDarkMode by rememberSaveable { mutableStateOf(true) }`), `SettingsDialog.kt`, `gps_prefs`, `calendar_prefs`, `planner_settings` |
| **U-03** | **앱 바로가기(Shortcuts) 및 위젯 딥링크 미작동** | 3개 앱 바로가기(`quick_record`, `view_stats`, `manage_goals`)가 모두 동일하게 `MainActivity`만 실행하여 항상 탭 0으로 진입함. 홈 위젯은 `widget_title` 클릭 시에만 앱을 열며, `widget_goal_progress` 뷰에 목표 진행률 대신 `"갱신: MM/dd HH:mm"`만 표시 | 홈 화면에서 통계·목표로 즉시 이동하거나 위젯에서 목표 진행률·진행 중인 타이머·횟수 기록을 확인할 수 없음 | `res/xml/shortcuts.xml:3-35`, `GoalWidgetProvider.kt:44-65` (`widget_goal_progress`에 갱신 시각 문자열 할당) |
| **U-04** | **기록 화면(`MainScreen`) 과밀화 및 카드 공간 비효율** | 단일 `verticalScroll` 컬럼에 카테고리+템플릿+실시간/직접 4개 서브모드+메모+사진+위치+저장 버튼+당일 기록 목록이 전부 적층됨. 하단 `EntryCard`가 `isSelected = true`로 고정되어 모든 카드의 수정/삭제 버튼·사진이 상시 펼쳐짐 | 한 화면 스크롤 길이가 과도해 당일 기록 확인과 빠른 입력이 동시에 불편하며, 스와이프 Undo 삭제도 `StatsScreen` 일간 탭에만 있어 학습된 제스처가 일관되지 않음 | `MainScreen.kt:510-973`, `MainScreen.kt:963` (`isSelected = true`), `StatsScreen.kt:452-498` (`SwipeToDismissBox` + Undo Snackbar) |
| **U-05** | **타이머 일시정지 부재 및 1분 미만 측정 무음 폐기** | 실시간 측정 중 일시정지(Pause/Resume) 기능이 없음. 중지 시 `minutes = (savedSeconds / 60).toInt()`로 내림한 뒤 `if (minutes > 0)`일 때만 저장하므로 59초 이하 기록은 확인 안내 없이 사라짐 | 잠깐 휴식 시 타이머를 끊거나 재시작해야 하며, 50초 집중·짧은 체크성 활동 측정이 조용히 증발해 신뢰도 저하 | `PlannerViewModel.kt:545-623` (`stopTrackingAndSave`), `app/.../WearService.kt:117, 128` 동일 로직 |
| **U-06** | **날짜 선택과 시간 입력 불일치 및 자정 넘김 실패** | `MainScreen`의 `startTime`/`endTime`/`eventTime`이 `LaunchedEffect(Unit)`에서만 초기화되어 상단 날짜 화살표/DatePicker로 어제·과거 날짜를 선택해도 기간/이벤트 시각이 초기 진입 날짜 기준 그대로 유지됨. 또한 `calcMinutesFromTimestamps()`와 `EntryEditDialog`가 `endTime > startTime`만 허용해 23:30~00:30 입력 시 0분 처리 또는 기존 분 유지됨 | 과거 날짜를 선택해 기간/이벤트를 기록했는데 엉뚱한 날짜 타임스탬프로 저장되거나, 야간(자정 넘김) 활동이 0분으로 실패함 | `MainScreen.kt:302-315` (`LaunchedEffect(Unit)`), `MainScreen.kt:336-339`, `EntryEditDialog.kt:465-468`, `PlannerViewModel.kt:376` (`if (startTime > 0) startTime else _selectedDate.value`) |
| **U-07** | **템플릿 위치 정보 미반영** | `Template`에 `locationName`만 있고 위경도 좌표가 없으며, 템플릿 선택 시 `"📍 ... 템플릿 적용"` 토스트만 띄우고 실제 위치 상태를 반영하지 않음 | 자주 가는 장소(헬스장, 도서관 등) 템플릿을 눌러도 지도에 위치가 기록되지 않음 | `Template.kt:16` (`locationName`만 존재), `MainScreen.kt:475-503` (Toast만 출력) |
| **U-08** | **차트 단위 혼합, 12h 시계 충돌, 히트맵 월 기준 버그** | (1) 주간 스택바 및 월간 히트맵에서 `totalMinutes + totalCount`로 서로 다른 단위를 합산함. (2) `DailyClockView`가 `hourOfDay % 12`로 그려 오전/오후 일정이 겹침. (3) `HeatmapCalendar`가 `year`/`month` 인자 없이 `monthlyDailyStats.minOfOrNull { it.date }`로 월을 추정함 | 30분 운동과 3회 물 마시기가 `33`으로 합산 왜곡되고, 오전 9시와 밤 9시 활동이 시계 위에서 겹치며, 특정 조건에서 히트맵 월 경계가 어긋남 | `StatsScreen.kt:508, 541`, `StatsCalendars.kt:127, 131, 144, 151`, `DailyClockView.kt:40-88` |
| **U-09** | **지도(`MapScreen`) 탐색 제약 및 핀 과밀** | `WEEK`/`MONTH` 필터가 지도 내부 날짜 이동 UI 없이 외부 `selectedDate`/`currentYear`/`currentMonth`에 종속되며, 동일/인접 좌표 다수 핀에 대한 클러스터링이 없음 | 지도 탭에서 지난주·지난달 장소를 탐색하려면 다른 탭으로 나가 날짜를 바꿔야 하고, 자주 가는 장소의 핀이 겹쳐 선택이 어려움 | `MapScreen.kt:94-120` |
| **U-10** | **공유 공간 기능 불완전 및 Wear OS 단절** | (1) `CloudService.addReaction`과 `firestore.rules`의 `ownReaction()`이 구현되어 있으나 `ShareScreen` `FeedItemCard`에 반응 버튼 UI가 없음. (2) `SharedEntry`에 `entryType`/`count`가 없어 횟수·이벤트 기록이 `"0시간 0분 기록"`으로 노출됨. (3) Wear에서 `COUNT`/`EVENT` 유형을 다루지 못함 | 그룹 멤버가 횟수 기록을 공유해도 "0시간 0분"으로 보여 오해를 유발하며, 상호 격려(이모지 반응) 자체가 불가능함 | `ShareScreen.kt:705`, `CloudService.kt:42-54, 243`, `firestore.rules:33-38`, `WearApp.kt:86-131` |

---

### 2.3 목표 달성 지원 측면의 한계 (Goal-Achievement Gaps)

| 번호 | 한계 항목 | 증상 (Symptom) | 목표 달성 저해 영향 | 실제 코드/화면 근거 (Evidence) |
|---|---|---|---|---|
| **G-01** | **목표 진행률 계산 왜곡 및 횟수 목표·다중 목표 미작동** | `PlannerViewModel.categoryProgress`가 `goals`를 `monthlyStats`와만 결합해 `goal.category to ((statMap[goal.category] ?: 0) to goal.targetMinutes)`로 계산함. 또한 `GoalsScreen`은 `if (targetMin > 0)`일 때만 `LinearProgressIndicator`를 렌더링함 | ① 일간/주간 목표에 **월간 누적 시간**이 표시되어 오늘/이번 주 달성 판단 불가<br>② 횟수 목표(`targetCount > 0`)는 **진행률 바 자체가 표시되지 않음**<br>③ 동일 카테고리에 일간·주간·월간 목표를 함께 등록하면 Map 키 충돌로 마지막 목표만 남음 | `PlannerViewModel.kt:275-280`, `GoalsScreen.kt:178-181, 232-248` |
| **G-02** | **사전 계획(Planning) 없는 사후 기록 전용 구조** | 앱 이름은 `Planner`이나 "오늘/이번 주 할 일(Action Plan / Time Block)"을 세우고 체크·실행하는 계획 모델과 UI가 전혀 없음. `GoalsScreen`에서 목표를 눌러 바로 타이머를 시작하거나 오늘 계획으로 보내는 연결 동선도 없음 | 목표가 추상적인 월간 수치로만 머물고 "오늘 무엇을 언제 할 것인가"로 번역되지 않아 실행 전환율이 떨어짐 | `AppDatabase.kt` (계획 테이블 부재), `GoalsScreen.kt:183-259`, `MainScreen.kt` |
| **G-03** | **달성 피드백·페이스(Pace) 가이드 및 월 전환 UI 부재** | 목표 달성 시 자동 완료(`isCompleted`) 판정·축하 피드백·페이스 진단("하루 평균 N분 필요", "순조/지연")이 없음. `GoalsScreen`은 `currentYear`/`currentMonth`를 구독하면서도 헤더에 월 이동 컨트롤이 없음 | 목표 대비 현재 속도가 충분한지 알 수 없어 월말에 몰아서 실패하거나, 다른 달 목표를 보기 위해 `통계` 탭을 들렀다 와야 함 | `Goal.kt:17` (`isCompleted` 수동 토글 전용), `GoalsScreen.kt:62-141, 190-194` |
| **G-04** | **목표 리마인더 및 비활성 넛지 결함** | `checkAndNotifyGoalReminder()`가 진입 시 1회 실행되며 `yearMonth` 필터 없이 `getAllGoals()` 전체를 조회하고 `monthlyStats.value`(초기 수집 전 빈 리스트 가능)와 비교함. `InactivityCheckWorker`는 24시간 주기 실행이라 설정 시각(`targetHour`) 이전에 깨어나면 그날 알림을 건너뜀 | 이미 끝난 과거 월 목표나 아직 데이터 로딩 전인 상태에서 잘못된 미달성 알림이 울리거나, 정작 저녁 리마인더는 작동하지 않아 행동 촉발 실패 | `PlannerViewModel.kt:816-851`, `InactivityCheckWorker.kt:27-30`, `PlannerApp.kt` |
| **G-05** | **회고(Reflection) 및 세부 목표 기여도 추적 부재** | 주간/월간 목표 미달성 원인·성과를 기록하는 회고 흐름이 없고, `Entry`와 `Goal` 간 직접 연결(`goalId`)이 없어 동일 카테고리 내 세부 목표(예: 기술-알고리즘 vs 기술-사이드프로젝트)별 기여 분리가 불가함 | 실패 패턴 학습 및 다음 주기 목표 난이도 조정이 불가능함 | `Entry.kt`, `Goal.kt`, `AppDatabase.kt` |

---

### 2.4 기술·동기화·문서 정합성 리스크 (Structural & Sync Consistency Risks)

1. **Wear ↔ Phone ↔ Cloud ↔ Widget 연쇄 동기화 단절, 클록 오차 및 자정 경계 스테일 버그**:
   - `app/.../WearService.kt:153-155, 226-227`은 워치에서 `STOP` 또는 `ADD_ENTRY` 명령 수신 시 로컬 Room DB와 Google 캘린더에는 저장하지만, 클라우드 동기화(`PlannerViewModel.kt:931-986` `scheduleSync` 기반 — 현재 백그라운드 `CloudSyncWorker` 미구현)와 `GoalWidgetProvider` 갱신을 호출하지 않는다.
   - `WearDataManager.kt:58`은 부팅 후 경과 시간(`SystemClock.elapsedRealtime()`)인 `start_elapsed`를 워치로 전송하고, `WearApp.kt:45`는 워치 로컬의 `SystemClock.elapsedRealtime()`과 빼서 경과 초를 계산하므로 폰과 워치의 부팅 시각 차이(clock skew)만큼 타이머가 어긋난다.
   - `PlannerViewModel.kt:229-235`는 `init` 시점에 `Repository.getDayRange(System.currentTimeMillis())`를 1회만 고정 캡처해 `WearDataManager.syncTodayTotalMinutes`를 구독하므로, 앱 프로세스가 자정을 넘겨 유지되면 워치 Tile(`ActivityTileService`)과 Complication(`TodayTimeComplicationService`)의 오늘 누적 시간이 전날 값으로 고착된다.
2. **Firestore `CloudService.writeEntry` 업데이트 누락 및 `firestore.rules` 스키마 제약**:
   - `CloudService.kt:202-206`에서 기존 공유 기록 수정(`current.exists()`) 시 `update` 맵에 `locationName`이 누락되어 생성 시(`211행`, 단 이마저도 `photoUrl != null` 조건부)와 수정 시의 필드 일관성이 깨진다.
   - `firestore.rules:42-44`는 `/groups/{groupId}/entries/{entry}` 수정 허용 필드를 `['category', 'minutes', 'note', 'photoUrl', 'userName', 'date']`로 제한하고 있어 `locationName`, `entryType`, `count`, `goalProgressSnapshot` 등 확장 필드 수정이 차단된다. 또한 `/groups/{groupId}/goals` 서브컬렉션 규칙이 정의되어 있지 않다.
3. **중복 클래스 및 사문화(Dead) 코드 혼재**:
   - CSV 내보내기에 `CsvExport.kt` (`ExportViewModel`이 실제 사용)와 `CsvExporter.kt`(미사용, UTF-8 BOM + 한글 헤더)가 공존한다.
   - `AndroidManifest.xml:61-75`에 `PlannerFirebaseMessagingService.kt`와 `FcmService.kt` 두 개의 `FirebaseMessagingService`가 동시에 등록되어 있으며, 양쪽 모두 `onNewToken`의 서버 토큰 저장이 미구현 상태다.
4. **백업 범위 불완전 (`BackupCodec.kt`)**:
   - `BackupCodec` v2는 `entries`와 `goals`만 직렬화하고 `categories`(커스텀 카테고리 포함), `templates`를 누락한다. 향후 추가될 `plan_items`, `reflections`까지 포함하지 않으면 기기 변경/복원 시 커스텀 카테고리와 루틴 템플릿이 소실된다.

---

## 3. 목표 UX 원칙 및 목표 달성 프레임워크

### 3.1 UX 설계 원칙 5원칙

1. **점진적 권한·맥락 온보딩 (Progressive Permissions & Contextual Onboarding)**
   - 앱 설치 직후 무작정 시스템 권한 5개를 요구하지 않는다. 가치 제안 → 첫 핵심 목표 1~2개 설정 → 실제 해당 기능(리마인더 켜기, 지도/위치 첨부, 캘린더 연동)을 사용하는 순간 사전 안내 카드와 함께 권한을 요청한다.
2. **2탭 이내 핵심 행동 완료 (Two-Tap Core Action)**
   - 사용자가 앱이나 위젯·워치를 열었을 때 "계획 체크", "타이머 시작/일시정지", "자주 쓰는 템플릿 원탭 기록", "횟수 +1 증가"가 1~2탭 이내에 끝나야 한다.
3. **일관된 제스처 및 손실 없는 피드백 (Consistent Gestures & Lossless Feedback)**
   - 목록 삭제는 모든 화면(`오늘`, `인사이트`)에서 동일한 `스와이프 삭제 + 3초 Undo Snackbar`를 제공한다. 1분 미만 측정도 버리지 않고 초 단위로 보존하거나 저장 여부를 명확히 확인한다.
4. **단위와 기간의 수학적 정직성 (Mathematical Honesty in Units & Periods)**
   - 시간(분/초)과 횟수(회)는 절대 더하지 않는다. 일간 목표는 일간 범위로, 주간 목표는 주간 범위로, 월간 목표는 월간 범위로만 계산하며, 오전과 오후는 24시간 축에서 명확히 분리한다.
5. **멀티 서피스 단일 진실 원천 (Cross-Surface Single Source of Truth)**
   - 폰 앱, 홈 위젯, Wear OS(앱·Tile·Complication), 그룹 클라우드 피드가 동일한 도메인 규칙(`durationSeconds`, 목표 진행률, 자정 날짜 경계)을 공유하고 상호 연쇄 갱신된다.

### 3.2 목표 달성 프레임워크 (4-Stage Plan–Do–Review Loop)

Planner가 단순 "사후 기록장"에서 진정한 "목표 달성 플래너"로 진화하기 위해 모든 화면과 데이터 구조를 4단계 폐쇄 루프로 정렬한다.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    Planner 4-Stage Goal Achievement Loop                │
│                                                                         │
│   [1. SET: 목표 구조화] ──────▶ [2. PLAN: 오늘/이번 주 배치]              │
│   • 기간(일/주/월/기한형)         • 목표에서 "오늘 계획" 자동/수동 생성     │
│   • 지표(시간 vs 횟수)            • 타임블록(시간대) 또는 체크 할 일 배치     │
│   • 세부 목표 제목 & 연결         • 미완료 전일 계획 오늘로 이월(Carry-over)│
│            ▲                                    │                       │
│            │                                    ▼                       │
│   [4. REFLECT & ADAPT: 회고·보정] ◀── [3. TRACK: 무마찰 실행·기록]        │
│   • 실시간 페이스(오늘 N분 필요)    • 계획 카드에서 원탭 타이머/완료        │
│   • 목표 자동 달성 & 축하 피드백    • 일시정지/재개 & 초단위 정밀 저장      │
│   • 주간/월간 회고 & 다음 목표 제안 • 템플릿(위치포함)/횟수(+1)/위젯/워치   │
└─────────────────────────────────────────────────────────────────────────┘
```

1. **Set (목표 구조화)**: 기간(`DAILY`/`WEEKLY`/`MONTHLY`/`CUSTOM`)과 측정 지표(`DURATION`/`COUNT`/`BOTH`)를 분리하고, 카테고리가 같더라도 목적별로 독립 목표(`Goal.id`)를 세울 수 있게 한다.
2. **Plan (오늘/이번 주 배치)**: 설정된 목표가 오늘의 실행 항목(`PlanItem`)으로 연결된다. 일간·주간 목표는 오늘 할 일 후보로 자동 제안되며, 사용자는 체크리스트 또는 타임블록으로 오늘 일정을 확정한다.
3. **Track (무마찰 실행·기록)**: 오늘의 계획 카드에서 바로 `[▶ 시작]` 또는 `[✓ +1회]`를 누르면 타이머/기록이 해당 `goalId` 및 `planItemId`와 함께 저장된다.
4. **Reflect & Adapt (페이스 피드백·회고·조정)**: 실시간 페이스 배지(예: `순조 +15분`, `오늘 40분 필요`), 목표 100% 달성 시 자동 완료 및 축하 피드백, 주간·월간 회고 카드(`Reflection`)를 통해 다음 주기 목표량을 현실적으로 보정한다.

---

## 4. 전체 화면 구성(IA) 및 핵심 UX 흐름 재설계

### 4.1 AS-IS vs TO-BE 정보 구조(IA) 비교

#### AS-IS vs TO-BE 구조 대비
- **AS-IS**:
  - `MainActivity.kt` 내 `selectedTab` 5탭: `기록` / `통계` / `지도` / `목표` / `공유`
  - 상단 톱니바퀴 → `SettingsDialog` (내부에서 다크모드, 캘린더, 카테고리, 백업/복원 다이얼로그를 중첩 호출)
  - 문제: `지도` 탭이 1차 내비게이션을 차지해 일상 빈도 대비 비중이 과도하고, `기록`과 `목표`가 단절되며, 입력 폼과 목록이 한 화면에 몰려 있음.
- **TO-BE (권고안: 4탭 코어 + 전용 설정 화면 + 바텀시트 캡처)**:
  - **하단 내비게이션 4탭**으로 인지 부하를 낮추고 핵심 루프(`오늘 → 목표 → 인사이트 → 함께`)를 직관화한다.
  - **`지도`의 재배치 결정 기준**: 위치 기록은 전체 기록 중 GPS 활성 시에만 생성되는 부가 컨텍스트이므로 단독 1차 탭에서 **`인사이트` 내 `장소(Map)` 서브뷰**로 통합한다. 단, 기록 목록·인사이트에서 위치 배지 탭 시 `insights/map?focusEntryId={id}`로 즉시 진입하는 딥링크는 유지해 탐색 손실이 없도록 한다.

```
[TO-BE 앱 전체 IA 구조]

Planner Root (Navigation Compose)
├── BottomBar Tab 1: 오늘 (Today)                  [route: "today"]
│   ├── 상시 미니 타이머 바 (측정/일시정지 중일 때 고정 노출)
│   ├── 오늘 목표 페이스 요약 스트립 (오늘 달성률 / 스트릭)
│   ├── 오늘의 계획 (PlanItem 체크·원탭 타이머 시작)
│   ├── 빠른 템플릿 칩 (원탭 실행 / 위치 포함)
│   └── 오늘 타임라인 & 기록 목록 (접힘 카드 + 스와이프 Undo)
│       └── [+ 기록/타이머] FAB 또는 바텀 바 → [ModalBottomSheet: 빠른 입력 / 실시간 타이머]
│
├── BottomBar Tab 2: 목표 (Goals)                  [route: "goals"]
│   ├── 상단 월/주 전환 헤더 + 기간 필터 (전체/일간/주간/월간/기한)
│   ├── 전체 달성 요약 & 페이스 진단 배너
│   └── 목표 카드 리스트 (시간/횟수 정확한 진행률 바, 페이스 배지, [오늘 계획 추가], [▶ 시작])
│
├── BottomBar Tab 3: 인사이트 (Insights)           [route: "insights"]
│   ├── 세그먼트 탭: [일간] | [주간] | [월간] | [장소(Map)]
│   ├── 일간: 24시간 수직 타임라인(12h 시계 대체) + 계획 대 실행 비교 + 당일 내역
│   ├── 주간: 시간/횟수 분리 스택바 + 카테고리 추세 + [주간 회고 작성/보기]
│   ├── 월간: 월 누적 추세 + 도넛 + 정확한 월 기준 히트맵 + 월간 회고
│   └── 장소(Map): 독립 기간 선택기 + 마커 클러스터링 + 장소별 투자 시간 요약 + [이 장소에서 기록]
│
├── BottomBar Tab 4: 함께 (Social)                 [route: "social"]
│   ├── 로그인 / 그룹 생성·참여 카드
│   ├── 그룹 주간 목표 챌린지 보드 (/groups/{groupId}/goals)
│   └── 그룹 활동 피드 (시간/횟수/이벤트 정확 포맷 + 이모지 반응 바)
│
├── TopBar 진입 전용 화면: 설정 (Settings)         [route: "settings"]
│   ├── 화면 테마 (시스템 / 라이트 / 다크 — DataStore 영구 저장)
│   ├── 권한 상태 대시보드 (알림 / 위치 / 캘린더 — 미허용 시 맥락 안내 후 요청)
│   ├── 알림 & 페이스 리마인더 (시각 선택, 스트릭 보호 알림 on/off)
│   ├── 카테고리 & 템플릿 통합 관리
│   ├── Google 캘린더 & Wear OS 연동 상태
│   └── 데이터 백업 / 복원 (JSON v3 / CSV)
│
└── 최초 1회 흐름: 온보딩 (Onboarding)             [route: "onboarding"]
    └── 1. 핵심 가치 소개 → 2. 첫 목표/카테고리 빠른 선택 → 3. 리마인더 시각 설정(알림 권한 요청)
```

#### `Navigation Compose` 전환 및 딥링크 URI 규격
`app/build.gradle.kts`에 이미 포함된 `androidx.navigation:navigation-compose:2.7.6`을 활성화하여 `MainActivity` 내 `selectedTab` 정수 상태 분기를 대체한다.

| 진입 경로 / 출처 | 표준 딥링크 URI / Route | 동작 명세 | 연동 대상 |
|---|---|---|---|
| 앱 바로가기 `quick_record` | `planner://record?mode=manual` | `오늘` 탭 진입 후 즉시 기록 바텀시트 오픈 | `res/xml/shortcuts.xml` |
| 타이머 바로가기 / 위젯 `[시작]` | `planner://timer?goalId={id}&category={key}` | `오늘` 탭 진입 후 타이머 시트 오픈(또는 `goalId` 지정 시 즉시 시작 확인) | `GoalWidgetProvider`, `shortcuts.xml` |
| 앱 바로가기 `view_stats` | `planner://stats?period=weekly` | `인사이트` 탭(`period` 파라미터 반영) 직접 진입 | `res/xml/shortcuts.xml` |
| 앱 바로가기 `manage_goals` / 위젯 목표 영역 | `planner://goals` | `목표` 탭 직접 진입 | `res/xml/shortcuts.xml`, `GoalWidgetProvider` |
| 목표 알림 / 위젯 특정 목표 클릭 | `planner://goal/{goalId}` | `목표` 탭 진입 후 해당 목표 상세/액션 시트 포커스 | `InactivityCheckWorker`, `PlannerFirebaseMessagingService` |
| 기록 카드/인사이트 위치 배지 클릭 | `planner://insights/map?focusEntryId={entryId}` | `인사이트` > `장소(Map)` 서브뷰 이동 및 해당 핀 포커스 | `EntryCard`, `StatsScreen` |

---

### 4.2 핵심 사용자 여정(User Journeys) 5종 상세 설계

#### 여정 1: 첫 실행 온보딩 및 점진적 권한 흐름
```
[앱 최초 실행] ──(onboardingCompleted == false)──▶ [Step 1: 가치 소개]
                                                         │ ("목표를 세우고, 오늘 계획하고, 원탭 기록")
                                                         ▼
                                                  [Step 2: 첫 목표 빠른 생성]
                                                   • 프리셋 선택 (예: 매일 운동 30분 / 매일 독서 20분)
                                                   • 또는 건너뛰기
                                                         │
                                                         ▼
                                                  [Step 3: 저녁 리마인더 시각 설정]
                                                   • "매일 오후 8시에 목표 리마인더를 받으실래요?"
                                                   • [켜기] 선택 시에만 POST_NOTIFICATIONS 요청
                                                         │
                                                         ▼
                                                  [오늘(Today) 메인 진입]
                                                   • 위치/캘린더 권한은 미요청 상태 유지
                                                   • 추후 '위치 켜기' 또는 '캘린더 연동' 탭 시
                                                     설명 다이얼로그 → 시스템 권한 요청 (Contextual)
```
- **상태 전이**: `onboardingCompleted`는 `DataStore`(`UserPreferences`)에 영구 저장된다. 권한 거부 시에도 핵심 기능(타이머, 계획, 목표, 통계, 백업)은 100% 정상 동작하며 `설정 > 권한 대시보드`에서 언제든 재활성화할 수 있다.

#### 여정 2: 일간 계획 & 무마찰 기록/타이머 흐름 (Pause · `<60s` · 자정 넘김 · 템플릿 위치 · 스와이프 Undo)
```
┌───────────────────────────────────────────────────────────┐
│ 오늘 · 7월 12일 (일)   ◀  [오늘]  ▶          [⚙ 설정]      │
├───────────────────────────────────────────────────────────┤
│ ▶ 측정 중: 기술 · 백엔드 학습  [ 00:24:18 ]  [⏸] [⏹]     │ ← 상시 미니 타이머 바
├───────────────────────────────────────────────────────────┤
│ 🎯 오늘 목표 페이스: 2/3 완료 · 🔥 5일 연속 달성           │
│                                                           │
│ 📋 오늘의 계획 (2/3)                        [+ 계획 추가]  │
│  [✓] 아침 러닝 30분 (운동)                  완료 · 32분    │
│  [ ] 백엔드 학습 60분 (기술)           [▶ 시작] [직접기록] │
│  [ ] 물 2L 마시기 4회 (건강)                2/4회  [+1]    │
│                                                           │
│ ⚡ 빠른 템플릿 (자주 쓰는 루틴)                            │
│  [🏃 공원 러닝 30분 📍]  [📖 잠자기전 독서 20분]  [+ 관리] │
│                                                           │
│ 📝 오늘 기록 (3건)                                         │
│  ● 운동  07:10~07:42 (32분) · 공원 📍            [편집 ▾] │ ← 기본 접힘 상태
│  ← 스와이프 시 삭제 + 하단 Snackbar "삭제됨 [실행취소]"     │
└───────────────────────────────────────────────────────────┘
                     [ + 빠른 기록 / 타이머 ] (고정 FAB)
```
- **2단계 바텀시트 입력**: `+ 빠른 기록 / 타이머` 또는 `[직접기록]` 탭 시 모달 바텀시트 오픈.
  - **1단(필수)**: 카테고리(또는 연결 목표) 선택 + 방식 탭(`[타이머]` / `[시간입력]` / `[기간입력]` / `[횟수]` / `[이벤트]`).
  - **2단(선택 접힘 토글)**: 메모, 사진 첨부, 위치(`LocationRow`), 캘린더 동기화 토글.
- **핵심 엣지 케이스 처리**:
  1. **일시정지/재개 (`Pause`/`Resume`) 및 기기 간 클록 오차 제거**: `ActiveTimerState`에 `accumulatedSeconds`, `resumedAtEpochMs`(Wall-Clock Epoch), `status`(`RUNNING`/`PAUSED`/`IDLE`)를 저장하여 일시정지 중에는 `TrackerService` 알림을 `"일시정지됨 (24:18)"`으로 유지하고 재개 시 누적 시간에 이어서 카운트한다. Wear OS DataLayer(`/tracking_state`)에도 기기 로컬 `SystemClock.elapsedRealtime()` 대신 `resumedAtEpochMs` + `accumulatedSeconds` + `status`를 전송해 폰↔워치 부팅 시각 차이(clock skew)를 제거한다.
  2. **1분 미만 측정 처리 (Phase 0 vs Phase 1 단계적 전환)**:
     - **Phase 0 (Room v14 제약 하 안전 방어)**: v14 스키마에는 `minutes: Int`만 존재해 `0분` 행 저장 시 `EntryDao.getHourlyStatsInRange` (`AND minutes > 0`), 차트, 위젯, `ShareScreen` (`"0시간 0분 기록"`)에서 무음 누락/왜곡이 발생한다. 따라서 Phase 0에서는 `0분` 행을 DB에 넣지 않고 폐기 전 확인 다이얼로그(`"1분 미만은 저장되지 않습니다 — [계속 측정] / [1분으로 보정 저장(선택)] / [폐기]"`)로 무음 증발만 우선 차단한다.
     - **Phase 1 (`Entry.durationSeconds` 도입 이후)**: 중지 시 `elapsedSeconds < 60`이면 확인 시트(`"42초 측정되었습니다. 기록으로 저장할까요?"`)에서 `[1분 미만(42초)으로 저장]` 시 `Entry.durationSeconds = 42`, `Entry.minutes = 0`으로 정밀 저장하고 `EntryCard`(`"42초"`), `EntryDao.getHourlyStatsInRange`(`durationSeconds > 0`), `CsvExport` 및 통계(`SUM(durationSeconds)`)에 정확히 반영한다.
  3. **날짜 선택 동기화 · 자정 넘김 보정 · 익일 24h 타임라인 스필오버**: `selectedDate`가 바뀔 때마다 바텀시트의 기준 날짜를 자동 재바인딩한다. 기간 입력(`MainScreen` 및 `EntryEditDialog`) 시 **`endTime < startTime`**(엄격한 미만 조건)이면(예: `23:30` 시작 ~ `00:30` 종료) `"다음 날 00:30 종료 (+1일, 60분)"` 칩을 표시하고 `endTime + 24h`로 계산하며, **`endTime == startTime`**인 경우는 0분 유효하지 않은 범위로 간주해 저장을 차단하고 안내한다. 날짜 귀속(`Entry.date`)은 시작 시각 기준일(`Repository.getDayRange(startTime).first`)을 원칙으로 하되, 익일 `인사이트 > 일간` 24h 타임라인에서는 `startTime < dayEnd AND endTime > dayStart` 스필오버 조회를 통해 `00:00~00:30` 구간을 이어서 표시한다.
  4. **템플릿 위치 적용**: `Template`이 `latitude`/`longitude`/`locationName`을 함께 저장하므로 템플릿 원탭 시 위치 상태까지 즉시 세팅된다.
  5. **계획 연동 삭제/Undo 정합성**: 오늘의 계획(`PlanItem`)과 연결된 `Entry`를 스와이프 삭제하면 연결 `PlanItem`은 `PENDING`(`linkedEntryId = null`)으로 자동 복귀하고, 3초 Undo(`restoreEntry`) 시 새로 발급된 `Entry.id`로 `PlanItem.linkedEntryId`를 재연결해 `DONE` 상태를 복원한다.

#### 여정 3: 목표 설정 → 오늘 계획 → 달성 추적 흐름
```
[목표(Goals) 탭]
┌───────────────────────────────────────────────────────────┐
│ ◀ 2026년 7월 ▶             [전체] [일간] [주간] [월간]     │
├───────────────────────────────────────────────────────────┤
│ ● 운동 · 주간 러닝 150분              [순조 · 하루 20분↑]  │
│ ████████████░░░░  110분 / 150분 (73%)                     │
│ [오늘 계획에 추가]   [▶ 지금 시작]   [수정]                │
├───────────────────────────────────────────────────────────┤
│ ● 외국어 · 매일 영단어 복습 2회        [오늘 미달성]        │
│ ██████████░░░░░░  1회 / 2회 (50%)                         │
│ [+1회 바로 기록]     [오늘 계획에 추가]                    │
└───────────────────────────────────────────────────────────┘
```
- **정확한 다차원 진행률**: `DAILY` 목표는 선택일(`selectedDate`) 범위, `WEEKLY`는 해당 주 범위, `MONTHLY`는 선택 월 범위, `CUSTOM`은 `startDate~endDate` 범위로 집계한다. `GoalsScreen` 상단 월 뷰(`◀ YYYY년 M월 ▶`)는 `startDate <= selectedMonthEnd AND endDate >= selectedMonthStart` 기간 겹침 쿼리를 사용해 일간/주간/월간/기한형 목표가 모두 해당 월에 누락 없이 노출된다. `targetType == COUNT`일 때는 `SUM(count)`를, `targetType == BOTH`(시간+횟수 복합 목표)일 때는 시간·횟수 진행률 바를 함께 렌더링한다.
- **즉시 실행 연결**: `[오늘 계획에 추가]` 클릭 시 해당 날짜의 `PlanItem`으로 즉시 삽입되고, `[▶ 지금 시작]` 클릭 시 `goalId`가 바인딩된 채 타이머가 즉시 시작된다.
- **자동 달성 & 축하**: `current >= target` 도달 시 `autoComplete == true`인 목표는 자동으로 `status = COMPLETED`, `completedAt = now` 처리되고 스낵바/배지로 축하 피드백을 제공한다.

#### 여정 4: 인사이트(24h 타임라인 · 단위 분리 차트 · 지도 · 주간 회고) 흐름
- **일간 뷰**: 기존 12시간 중첩 `DailyClockView`를 **24시간 수직 타임블록 타임라인(00:00~24:00)**으로 교체하여 오전/오후 충돌을 원천 제거하고, 계획(`PlanItem` 점선 블록)과 실제 기록(`Entry` 실선 블록)을 나란히 대비한다. 전날 시작해 자정을 넘긴 기록(`startTime < dayEnd AND endTime > dayStart`)도 당일 `00:00~endTime` 구간으로 클리핑해 표시한다.
- **주간/월간 뷰**:
  - 차트 상단에 `[시간 기준]` / `[횟수 기준]` 세그먼트 토글을 두어 `totalMinutes + totalCount` 혼합 합산을 완전히 분리한다.
  - `HeatmapCalendar`는 외부에서 명시적으로 전달받은 `(year, month)`를 기준으로 1일~말일 그리드를 생성한다.
  - 주간/월간 하단에 **`주간 회고 카드(Reflection)`**를 배치해 해당 주 달성률 요약과 함께 "잘한 점 / 방해 요인 / 다음 주 조정"을 1분 내 작성하고, 미달 목표에 대해 "다음 주 목표량 15% 하향 조정 제안"을 제공한다.
- **장소(`Map`) 서브뷰**: 인사이트 내 `장소` 탭에 독립적인 기간 필터(`전체` / `이번 주` / `이번 달` + 월 이동 화살표)를 두고, 인접 좌표 마커 클러스터링(`N건 · 총 X시간 Y분`) 및 장소별 누적 통계 바텀시트를 제공한다.

#### 여정 5: 멀티 서피스 (Wear OS · 홈 위젯 · 알림) 연동 흐름
```
[Wear OS 워치]                     [Phone :app]                    [외부 서피스]
 • Tile / Complication ──(DataClient)──▶ WearViewModel/WearDataManager
   (오늘 목표% + 시간 + 스트릭)           ▲        │
 • 빠른 기록(시간/횟수/이벤트) ──(Message)─┘        ├─▶ Room DB 저장
 • 타이머 시작/일시정지/종료                      ├─▶ CalendarSyncManager
                                                 ├─▶ CloudSyncWorker (Firestore 피드)
                                                 └─▶ GoalWidgetProvider 브로드캐스트
                                                      (오늘 목표% · 활성타이머 · 원탭 시작)
```
- **자정 경계 자동 재구독 및 클록 동기화**: `PlannerViewModel`이 날짜 변경(`ACTION_DATE_CHANGED` / `ACTION_TIME_CHANGED` 또는 자정 타이머 Flow)을 감지해 `todayRange`를 재계산하고 `WearDataManager`와 `GoalWidgetProvider`를 자동 갱신한다. 또한 `/tracking_state`는 Wall-Clock Epoch(`resumedAtEpochMs` + `accumulatedSeconds` + `status`)로 동기화해 폰↔워치 간 부팅 시간 차이에 의한 타이머 오차를 제거한다.
- **Wear → Widget / Cloud 연쇄 단계화**: Phase 0에서는 `app/.../WearService.kt`가 즉시 `GoalWidgetProvider` 브로드캐스트만 갱신하고, `SyncManager`/`CloudSyncWorker`가 구축되는 Phase 1부터 `CloudSyncWorker`를 통한 Firestore 그룹 피드 연쇄 동기화를 활성화한다.
- **Wear 유형 확장**: `WearApp`의 `CategorySelectScreen`이 `CategoryEntity.entryType`(`DURATION`/`COUNT`/`BOTH`)에 따라 시간 타이머 또는 `+1/-1` 횟수 카운터, 원탭 이벤트 기록 화면으로 분기한다.
- **정확 시각 기반 알림**: `WorkManager`를 `OneTimeWorkRequest` 지연 계산 체이닝(목표 시각까지 남은 ms 계산) 또는 정확 시각 스케줄러로 전환해 `targetHour:targetMinute`에 1일 1회 안정 발송하고, 스트릭 유지 마감 임박(`21:00` 기준 당일 미기록 시) 넛지를 제공한다.

---

## 5. 데이터 구조 및 동기화·아키텍처 재설계

### 5.1 AS-IS vs TO-BE 엔티티 상세 설계

#### 엔티티 관계도 (ER Diagram)
```
CategoryEntity (1) ──────< (0..N) Goal (1) ──────< (0..N) PlanItem
     │                              │                       │
     │ (key/name)                   │ (goalId, nullable)    │ (planItemId, nullable)
     ▼                              ▼                       ▼
  Template (0..N) ─────────────▶ Entry (0..N) ◀─────────────┘
     (location coords + goalId)     │ (durationSeconds, syncId, updatedAt)
                                    ▼
                              SharedEntry (Firestore /groups/{groupId}/entries)

Reflection (독립/기간 단위: DAILY/WEEKLY/MONTHLY, periodKey)
ActiveTimerState (단일 활성 타이머 상태: paused/accumulatedSeconds)
UserPreferences (DataStore: theme, onboarding, reminder, gps, calendar)
```

#### 엔티티별 AS-IS vs TO-BE 명세표

1. **`CategoryEntity` (`categories`)**
   - **AS-IS**: `name`(PK), `displayName`, `colorHex`, `isDefault`, `entryType`
   - **TO-BE 추가/변경**:
     - `sortOrder: Int = 0` (사용자 지정 정렬 순서)
     - `isArchived: Boolean = false` (소프트 삭제 — 기존 `Entry` 이력 보존 및 통계 명칭 유지)
     - **`CategoryDao` 쿼리 분리(필수)**:
       - `getActiveCategories()`: `WHERE isArchived = 0 ORDER BY sortOrder ASC` — 입력 칩, 템플릿 생성, 목표 생성, `WearDataManager.syncCategories`에 사용.
       - `getAllCategoriesIncludingArchived()`: `ORDER BY sortOrder ASC` — 과거 `Entry`·`Goal`·통계 화면의 `categoryMap` 조회에 사용하여 아카이브된 커스텀 카테고리의 표시명(`displayName`)과 색상(`colorHex`)이 소실되지 않도록 보존.
     - **규칙**: 기본 6개 카테고리(`HEALTH`, `MIND`, `FAMILY`, `LANGUAGE`, `FINANCE`, `TECHNOLOGY`)는 `name` 불변 키 유지, 커스텀 카테고리 삭제 시 물리 삭제 대신 `isArchived = true` 처리.

2. **`Goal` (`goals`) — 다중 기간·단위·페이스 지원 전면 재설계**
   - **AS-IS**: `id`(PK), `yearMonth`, `category`, `description`, `targetMinutes`, `targetCount`, `periodType` (`DAILY`/`WEEKLY`/`MONTHLY`), `deadline`, `isCompleted` (`Goal.kt:10, 15`, `GoalsScreen.kt:266` 기준 `DAILY`/`WEEKLY` 목표도 `yearMonth = "2026-07"` 형태로 저장됨)
   - **TO-BE 스키마**:
     - `id: Long` (PK, autoGenerate)
     - `yearMonth: String = ""` (**하위 호환용 유지** — `BackupCodecTest.kt:8`의 `Goal(id = 2, yearMonth = "2026-12", ...)` 생성자 호환 및 레거시 참조용)
     - `title: String = ""` (목표명, 기존 `description` 이관/통합)
     - `category: String` (인덱스, `CategoryEntity.name` 참조)
     - `periodType: String = "MONTHLY"` (`"DAILY"`, `"WEEKLY"`, `"MONTHLY"`, `"CUSTOM"`)
     - `periodKey: String = ""` (예: `"2026-07-12"`, `"2026-W28"`, `"2026-07"`, `"CUSTOM"` — 단, 레거시 `DAILY`/`WEEKLY` 행은 `"YYYY-MM"`을 맹목 복사하지 않고 `legacyYearMonth` 호환 또는 `""`/레거시 표식으로 분리해 `"YYYY-MM-DD"`/`"YYYY-Www"` 포맷 오염 방지)
     - `startDate: Long = 0` / `endDate: Long = 0` (목표 유효 기간 시작/종료 ms; `CUSTOM` 기한형 및 페이스·월간 겹침 조회 기준)
     - `targetType: String = "DURATION"` (`"DURATION"`, `"COUNT"`, `"BOTH"` — `GoalsScreen.kt:299-315`에서 시간+횟수 동시 설정된 복합 목표 보존)
     - `targetMinutes: Int = 0` (`"DURATION"` 또는 `"BOTH"` 기준 목표 분)
     - `targetCount: Int = 0` (`"COUNT"` 또는 `"BOTH"` 기준 목표 횟수)
     - `autoComplete: Boolean = true` (달성 시 자동 완료 여부)
     - `status: String = "ACTIVE"` (`"ACTIVE"`, `"COMPLETED"`, `"ARCHIVED"` — 기존 `isCompleted` 매핑)
     - `completedAt: Long? = null`
     - `createdAt: Long = 0`
   - **진행률 산출 · 조회 · 삭제 규칙 (핵심)**:
     - **월간 화면(`GoalsScreen` `◀ YYYY년 M월 ▶`) 조회 규칙**: 단순 `yearMonth == selectedMonth` 문자열 일치가 아니라 **`(startDate <= selectedMonthEnd AND endDate >= selectedMonthStart)` 기간 겹침 쿼리**를 사용해 `MONTHLY`뿐 아니라 신규 `DAILY`(`"2026-07-12"`)/`WEEKLY`(`"2026-W28"`)/`CUSTOM` 및 레거시 목표가 모두 해당 월에 노출되도록 보장한다.
     - 조회 기준일(`referenceDate`)과 `goal.periodType`에 따라 집계 범위 `[rangeStart, rangeEnd]`를 결정:
       - `DAILY` → `Repository.getDayRange(referenceDate)`
       - `WEEKLY` → `Repository.getWeekRange(referenceDate)`
       - `MONTHLY` → `Repository.getMonthRange(year, month)`
       - `CUSTOM` → `goal.startDate .. goal.endDate`
     - **매칭 규칙**: 해당 기간 내 `Entry` 중 `(entry.goalId == goal.id)`인 항목을 우선 집계하고, `entry.goalId == null`인 레거시/빠른 기록은 `entry.category == goal.category`로 보조 매칭한다(옵션으로 `strictGoalLink` 지원 가능).
     - **단위 계산**:
       - `targetType == "DURATION"` → `actualSeconds = SUM(durationSeconds)`, `actualMinutes = actualSeconds / 60`, `progress = actualSeconds / (targetMinutes * 60f)`
       - `targetType == "COUNT"` → `actualCount = SUM(count)`, `progress = actualCount / targetCount.toFloat()`
       - `targetType == "BOTH"` → 시간 비율(`actualSeconds / (targetMinutes * 60f)`)과 횟수 비율(`actualCount / targetCount.toFloat()`)을 **각각 독립 계산해 UI에 병행 표시**하고, 통합 진행률은 `min(timeProgress, countProgress)`(또는 평균, `autoComplete`는 시간·횟수 모두 `>= 1.0f` 도달 시 완료 처리).
     - **키 충돌 해소**: 진행률 Map의 키를 `goal.category`가 아닌 **`goal.id` (`Map<Long, GoalProgress>`)**로 변경한다.
     - **목표 삭제 정책**: `Entry.goalId`, `PlanItem.goalId`, `Template.goalId`에서 참조 중인 `Goal`을 삭제할 경우 과거 실행 이력·템플릿 손실을 막기 위해 **`ON DELETE SET NULL`** 외래키 정책(또는 `status = "ARCHIVED"` 소프트 아카이브)을 적용한다.

3. **`PlanItem` (`plan_items`, 신규 테이블)**
   - **필드**:
     - `id: Long` (PK, autoGenerate)
     - `date: Long` (인덱스, day-start ms)
     - `goalId: Long?` (nullable 인덱스, `Goal.id` 참조, `ON DELETE SET NULL`)
     - `category: String` (`CategoryEntity.name`)
     - `title: String`
     - `plannedMinutes: Int = 0`
     - `plannedCount: Int = 0`
     - `scheduledStartTime: Long? = null` (타임블록 시작 ms, 선택)
     - `scheduledEndTime: Long? = null` (타임블록 종료 ms, 선택)
     - `status: String = "PENDING"` (`"PENDING"`, `"IN_PROGRESS"`, `"DONE"`, `"SKIPPED"`)
     - `linkedEntryId: Long? = null` (`Entry.id` 연결)
     - `sortOrder: Int = 0`
     - `createdAt: Long`
   - **연결 기록 삭제·Undo 정합성 규칙**:
     - `PlanItem`과 연결된 `Entry`가 삭제되면(스와이프 삭제 등) 트랜잭션 내에서 해당 `PlanItem`을 **`status = "PENDING", linkedEntryId = null`**로 자동 원복한다.
     - 3초 Undo(`restoreEntry`) 실행 시 Room `autoGenerate`가 새 `Entry.id`를 발급하므로, `entry.planItemId`가 존재할 경우 동일 트랜잭션에서 **`PlanItem.linkedEntryId = restoredEntryId`, `status = "DONE"`**으로 자동 재연결한다.

4. **`Entry` (`entries`, 확장)**
   - **AS-IS**: `id`, `date`(index), `category`, `minutes`, `note`, `startTime`, `endTime`, `entryType`, `count`, `calendarEventId`, `photoUri`, `photoUrl`, `isSynced`, `latitude`, `longitude`, `locationName`, `syncId`, `legacyId`
   - **TO-BE 추가 필드**:
     - `goalId: Long? = null` (인덱스, 직접 연결된 목표 ID, `Goal` 삭제 시 `ON DELETE SET NULL`)
     - `planItemId: Long? = null` (실행을 완료한 계획 항목 ID)
     - `durationSeconds: Int = 0` (초 단위 정밀 시간)
     - `updatedAt: Long = 0` (최종 수정 타임스탬프 — 동기화/충돌 해결 기준)
   - **`durationSeconds` vs `minutes` 정합성·집계 및 `< 60초`·자정 스필오버 계약**:
     - **Room v14→v15 마이그레이션 백필**: 기존 모든 `Entry` 행은 `UPDATE entries SET durationSeconds = minutes * 60, updatedAt = CASE WHEN endTime > 0 THEN endTime ELSE date END`로 무손실 백필한다.
     - **`< 60초` 매핑 규칙**: Phase 1(Room v15) 이후 1분 미만(예: 42초) 기록 저장 시 `durationSeconds = 42`로 정확한 초를 보존하고, 하위 호환용 `minutes = durationSeconds / 60` (`>= 0`, 예: `0`)으로 저장한다(Phase 0 Room v14 단계에서는 `0분` 행 저장을 금지하고 사전 확인 다이얼로그로 방어).
     - **`< 60초` 누락 경로 3종 동반 수정**:
       1. `EntryDao.getHourlyStatsInRange` (`EntryDao.kt:88`): 기존 `AND minutes > 0` 조건을 **`AND durationSeconds > 0`**(및 `SUM(durationSeconds)`)으로 전환해 `< 60초` 기록이 시간대 차트·24h 타임라인에서 누락되지 않도록 한다.
       2. `EntryCard.kt:269`: 기존 `"${entry.minutes}분"` 고정 텍스트를 `durationSeconds in 1..59`일 때 **`"${entry.durationSeconds}초"`**로 분기 포맷팅한다.
       3. `CsvExport.kt:14`: `PlannerCoreTest.kt` `csvQuotesFreeText` 계약을 유지하면서 `durationSeconds` 값을 함께 내보내 `< 60초` 기록이 `0`분으로만 소실되지 않게 보존한다.
     - **24시간 타임라인 스필오버(Spillover) 쿼리**: 자정 넘김 기록(`Entry.date`는 시작일이지만 `endTime > dayEnd`)이 익일 타임라인에 누락되지 않도록 `EntryDao`에 `(date >= :dayStart AND date <= :dayEnd) OR (startTime > 0 AND startTime < :dayEnd AND endTime > :dayStart)` 조회 메서드를 추가한다.
     - **단일 집계 기준**: 향후 모든 통계(일간/주간/월간/시간대), 목표 달성률, 홈 위젯, Wear OS 시간 합계는 **`SUM(durationSeconds)`**를 단일 진실 원천으로 사용하여 반올림·내림 누락이나 플랫폼 간 오차가 없도록 통일한다(단, `tests/date-index.mjs` 호환 규칙은 5.2절 계약 준수).

5. **`ActiveTimerState` (신규 — `DataStore` 또는 단일행 테이블 `active_timer_state`)**
   - **필드**: `status: String` (`"IDLE"`, `"RUNNING"`, `"PAUSED"`), `accumulatedSeconds: Long`, `resumedAtEpochMs: Long` (Wall-Clock Epoch ms), `startedWallClock: Long`, `targetSeconds: Int`, `categories: Set<String>`, `goalId: Long?`, `planItemId: Long?`, `note: String`, `photoUri: String?`.
   - **역할 및 클록 오차 방지**: 기존의 휘발성 메모리+`tracker_prefs` 수동 조합과 기기 부팅 기준 `SystemClock.elapsedRealtime()` 의존(`WearDataManager.kt:58`, `WearApp.kt:45`)을 대체한다. Wall-Clock Epoch(`resumedAtEpochMs`)와 `accumulatedSeconds` 기반으로 경과 초를 계산(`accumulatedSeconds + (nowEpochMs - resumedAtEpochMs) / 1000`)하여 일시정지/재개, 프로세스 재생성, 폰↔워치 간 부팅 시각 차이(clock skew)에도 오차 없이 동기화된다.

6. **`Template` (`templates`, 확장)**
   - **AS-IS**: `id`, `name`, `category`, `note`, `durationMinutes`, `entryType`, `defaultCount`, `locationName`, `usageCount`, `createdAt`
   - **TO-BE 추가 필드**: `latitude: Double? = null`, `longitude: Double? = null`, `goalId: Long? = null` (`Goal` 삭제 시 `ON DELETE SET NULL`), `sortOrder: Int = 0`.

7. **`Reflection` (`reflections`, 신규 테이블)**
   - **필드**: `id: Long` (PK), `periodType: String` (`"DAILY"`, `"WEEKLY"`, `"MONTHLY"`), `periodKey: String` (Unique Index `[periodType, periodKey]`), `rating: Int` (1~5 만족도), `wins: String`, `blockers: String`, `nextAction: String`, `createdAt: Long`, `updatedAt: Long`.

8. **`UserPreferences` (`DataStore<Preferences>`, 신규 표준화)**
   - **통합 대상**: `MainActivity` 메모리 `isDarkMode` + `planner_settings` + `gps_prefs` + `calendar_prefs` + `goal_reminder_prefs`
   - **주요 키**: `themeMode` (`"SYSTEM"`, `"LIGHT"`, `"DARK"`), `onboardingCompleted: Boolean`, `gpsDefaultEnabled: Boolean`, `reminderEnabled: Boolean`, `reminderHour: Int`, `reminderMinute: Int`, `streakProtectionEnabled: Boolean`, `defaultCalendarId: Long?`, `lastSyncedAt: Long`.

---

### 5.2 동기화 · 백업 · 아키텍처 재설계

#### 1) Firestore `SharedEntry` · 그룹 목표 모델 및 `firestore.rules` / `tests/firestore.mjs` 계약 (원자적 선행 배포 원칙)
- **배포 순서 제약 (Phase 3 일괄 적용)**: `firestore.rules:42-44`의 `.hasOnly(['category', 'minutes', 'note', 'photoUrl', 'userName', 'date'])` allowlist가 `locationName` 및 확장 필드 수정을 차단하므로, **`CloudService.writeEntry` (`CloudService.kt:202-206`) 수정과 `SharedEntry` 신규 필드 배포는 반드시 `firestore.rules` 개정 및 `tests/firestore.mjs` 검증 배포 이후(Phase 3)에 원자적으로 진행**한다(Phase 0에 선행 배치 금지).
- **`CloudService.SharedEntry` 확장 및 버그 수정 (Phase 3)**:
  - 추가 필드: `entryType: String = "DURATION"`, `count: Int = 0`, `durationSeconds: Int = 0`, `updatedAt: Long = 0`, `goalProgressSnapshot: Map<String, Any>? = null` (선택적 달성률 스냅샷).
  - **`CloudService.writeEntry` (`CloudService.kt:202-206`) 수정**: 기존 문서 업데이트(`tx.update`) 맵에 `locationName`, `entryType`, `count`, `durationSeconds`, `updatedAt`를 포함하고, 신규 생성(`tx.set`, `211행`) 시 `photoUrl != null` 조건 없이 사용자 위치 공유 옵션에 따라 `locationName`을 일관되게 기록한다.
- **`firestore.rules` 개정 필수 항목 (Phase 3 선행 배포)**:
  - `/groups/{groupId}/entries/{entry}`의 `allow update` 조건 내 `.affectedKeys().hasOnly([...])` allowlist를 `['category', 'minutes', 'durationSeconds', 'entryType', 'count', 'note', 'photoUrl', 'locationName', 'userName', 'date', 'updatedAt', 'goalProgressSnapshot']`로 확장하고 `create` 시에도 `userId`/`id`/`reactions` 검증을 유지한다.
  - **`/groups/{groupId}/goals/{goalId}` 서브컬렉션 규칙 신설**: 그룹 멤버(`member()`)만 읽기 가능하고, 생성/수정/삭제는 작성자(`self(resource.data.userId)`) 또는 그룹 생성자만 허용하는 규칙을 추가한다.
  - **`tests/firestore.mjs` 회귀 테스트 확장**: 위 신규 필드 업데이트 허용/비허용 검증 및 `/groups/{groupId}/goals` 에뮬레이터 테스트 케이스를 동시 추가한다.
- **FCM 단일화**: `FcmService.kt`를 제거하고 `PlannerFirebaseMessagingService.kt`로 단일화(Phase 0 정리)하며 `AndroidManifest.xml`에서 중복 선언을 삭제한다. 이후 Phase 3에서 `onNewToken` 수신 시 `/users/{uid}/fcmTokens/{token}`에 토큰을 등록해 그룹 반응/목표 응원 푸시 기반을 마련한다.

#### 2) 오프라인 충돌 정책 및 멀티 서피스 연쇄 동기화
- **오프라인 멱등성**: `Entry.syncId`(UUID) + `Entry.updatedAt` 기반 Last-Write-Wins(LWW) + 멱등 업서트 적용. 오프라인 삭제 큐 `PendingDelete`는 유지하되, 수정/생성 큐는 `isSynced == false` 및 `updatedAt` 비교로 병합한다.
- **Wear OS 연쇄 동기화 · 클록 동기화 · 자정 경계 해결**:
  - **단계적 Wear 연쇄 동기화**: AS-IS 코드(`PlannerViewModel.kt:931-986`)에는 `CloudSyncWorker`가 존재하지 않으므로, **Phase 0**에서는 `app/.../WearService.kt`의 `STOP` / `ADD_ENTRY` 저장 경로에서 **`GoalWidgetProvider` 업데이트 브로드캐스트**를 먼저 호출하고, **Phase 1**에서 `SyncManager`/`CloudSyncWorker`가 추출된 직후 `CloudSyncWorker` 클라우드 연쇄 동기화 트리거를 연결한다.
  - **Wear↔Phone 클록 오차 제거**: `WearDataManager.kt:58`의 `start_elapsed`(`SystemClock.elapsedRealtime()`)와 `WearApp.kt:45`의 기기 로컬 계산을 폐기하고, Wall-Clock Epoch(`resumedAtEpochMs` + `accumulatedSeconds` + `status`) 기반으로 `/tracking_state`를 동기화한다.
  - `PlannerViewModel.kt:229-235`의 고정 `todayRange` 캡처를 제거하고, `currentDayStartFlow` (자정 경과 또는 시스템 날짜 변경 브로드캐스트 시 새 `dayStart` 방출)를 `flatMapLatest`로 구독해 자정이 지나도 워치 Tile/Complication 및 위젯이 즉시 `0분`으로 전환되게 한다.

#### 3) 로컬 백업(`BackupCodec` v3) · 복원 충돌 해결 · CSV(`CsvExport` 단일화)
- **`BackupCodec` v3 설계 및 시그니처 호환**:
  - `version: 3` 루트 객체에 `entries`, `goals`, `categories`, `templates`, `planItems`, `reflections` 배열을 포함한다.
  - **기존 `BackupCodec.decode(json): Pair<List<Entry>, List<Goal>>` 시그니처를 그대로 유지**해 `BackupCodecTest.kt:13, 17`과 100% 호환되도록 하고, 확장 복원용 **`BackupCodec.decodeV3(json): BackupDataV3`**(v1/v2 입력 시에도 `BackupDataV3`로 자동 승격)를 별도 제공한다.
  - `entry.durationSeconds` 누락된 v1/v2 파일 복원 시 자동으로 `durationSeconds = minutes * 60`을 채운다.
- **복원 충돌 해결 (`ExportViewModel.importDataFromJson` 개선)**:
  - 현재 `ExportViewModel.kt:184-193`은 `@Insert(OnConflictStrategy.ABORT)`로 동작해 기존 DB의 기본 카테고리·기존 ID와 충돌 시 복원 전체가 실패한다.
  - TO-BE v3 복원 트랜잭션은 **① 기본 6개 카테고리(`HEALTH`~`TECHNOLOGY`) 및 기존 `categories`는 `ABORT` 대신 `name`(`key`) 기준 병합/업서트**, **② 참조 무결성을 위해 `categories → goals → templates → entries → plan_items → reflections` 위상 정렬(topological) 순서로 삽입**, **③ 기존 행과 `id` 충돌을 막기 위해 새 autoGenerate ID를 발급하고 ID 리매핑 테이블(`oldGoalId -> newGoalId`, `oldPlanItemId -> newPlanItemId`, `oldEntryId -> newEntryId`)로 하위 FK를 재연결**한다.
- **CSV 단일화**: 미사용 `CsvExporter.kt`를 삭제하고 `CsvExport.kt`로 통일한다. `CsvExport.kt:14`는 `PlannerCoreTest.csvQuotesFreeText` 계약을 유지하면서 `durationSeconds` 값을 노출해 `< 60초` 기록이 `0`분으로만 소실되지 않도록 한다.

#### 4) 기존 테스트 호환성 계약 (구현 시 반드시 보존 또는 동시 갱신)
1. **`tests/date-index.mjs` 계약 (`tests/date-index.mjs:6-8`)**:
   - 해당 스크립트는 `AppDatabase.kt`에서 `CREATE INDEX IF NOT EXISTS index_entries_date ON entries(date)` 문자열을, `EntryDao.kt`에서 `SELECT category, SUM(minutes)...GROUP BY category` 시그니처를 정규식으로 추출해 SQLite 쿼리 플랜을 검증한다.
   - **대응 원칙**: `index_entries_date` 인덱스 명칭을 유지하며, 기존 `getStatsInRange` 쿼리를 유지한 채 초단위 집계를 위한 신규 DAO 메서드(예: `getDurationStatsInRange` — `SUM(durationSeconds)`)를 추가하거나, `getStatsInRange`를 변경할 경우 동일 커밋에서 `tests/date-index.mjs` 정규식과 인메모리 스키마를 동기 갱신한다. 또한 `EntryDao.getHourlyStatsInRange` (`EntryDao.kt:88`)도 `durationSeconds > 0` 기준으로 동기 수정한다.
2. **`BackupCodecTest.kt` 계약 (`BackupCodecTest.kt:8, 13, 17`)**:
   - `Goal` 데이터 클래스에 `yearMonth: String = ""` 및 신규 v15 필드의 기본값을 유지해 `Goal(id = 2, yearMonth = "2026-12", category = "운동", targetMinutes = 30)` 직접 생성 호출이 컴파일 호환되도록 보장하고, `BackupCodec.decode(json)`이 `Pair<List<Entry>, List<Goal>>`를 반환하도록 유지한다.
   - `roundTrip`, `acceptsLegacyWithoutGoals`, `rejectsInvalidValuesAndPaths`, `rejectsDuplicateKeysAndCorruptGoals` 4개 테스트의 검증 규칙(음수/오버플로/소수/타입 오류/경로 순회 `../a.jpg`/중복 `syncId`·`id`/손상 JSON)을 v3(`decodeV3`)에서도 그대로 유지·확장한다.
3. **`PlannerCoreTest.kt` 계약**:
   - `Entry.syncId` 불변성(`copy()` 시 유지, 신규 인스턴스 시 상이), `Streaks.calculate`, `CsvExport.write` CSV 따옴표 이스케이프, `Repository.getWeekRange`/`getMonthRange`/`getDayRange` DST 경계(23h/25h) 계약을 깨뜨리지 않는다.

#### 5) 아키텍처 리팩토링 (`PlannerViewModel` 책임 분리) & Room v14→v15+ 무손실 마이그레이션
- **`PlannerViewModel` (1,004줄) 분할**:
  - `TrackingManager` (타이머 상태·`ActiveTimerState`·`TrackerService`·일시정지/재개 제어)
  - `GoalProgressUseCase` (기간별/단위별 목표 진행률·페이스 진단·자동 달성 판정)
  - `PlanUseCase` (`PlanItem` 생성/이월/실행 연결)
  - `InsightsUseCase` (시간/횟수 분리 통계·24h 타임블록·회고)
  - `SyncManager` (`CloudService`·`CloudSyncWorker`·`WearDataManager`·`CalendarSyncManager`·`GoalWidgetProvider` 연쇄 갱신)
  - 경량 수동 DI 컨테이너(`AppContainer` in `PlannerApp.kt`) 도입으로 Hilt 없이도 ViewModel 단위 테스트 용이성 확보(추후 필요 시 Hilt 전환 가능).
- **Room `AppDatabase` v14 → v15 마이그레이션 (`MIGRATION_14_15`)**:
  - `entries` 테이블: `goalId INTEGER`, `planItemId INTEGER`, `durationSeconds INTEGER NOT NULL DEFAULT 0`, `updatedAt INTEGER NOT NULL DEFAULT 0` 컬럼 추가 + `UPDATE entries SET durationSeconds = minutes * 60, updatedAt = CASE WHEN endTime > 0 THEN endTime ELSE date END` + `CREATE INDEX IF NOT EXISTS index_entries_goalId ON entries(goalId)`.
  - `goals` 테이블: `title TEXT NOT NULL DEFAULT ''`, `periodKey TEXT NOT NULL DEFAULT ''`, `startDate INTEGER NOT NULL DEFAULT 0`, `endDate INTEGER NOT NULL DEFAULT 0`, `targetType TEXT NOT NULL DEFAULT 'DURATION'`, `autoComplete INTEGER NOT NULL DEFAULT 1`, `status TEXT NOT NULL DEFAULT 'ACTIVE'`, `completedAt INTEGER`, `createdAt INTEGER NOT NULL DEFAULT 0` 추가 및 안전 백필:
    - `description → title`, `isCompleted → status('COMPLETED'/'ACTIVE')`.
    - **`yearMonth` 기간 안전 이관**: `periodType == 'MONTHLY'`인 행만 `periodKey = yearMonth`로 복사하고, `GoalsScreen.kt:266` 때문에 `yearMonth = "YYYY-MM"`이 저장된 레거시 `DAILY`/`WEEKLY` 행은 `"YYYY-MM-DD"`/`"YYYY-Www"` 포맷 오염을 막기 위해 `periodKey`에 월 문자열을 맹목 복사하지 않는다(`periodKey = ''` 또는 레거시 표식 유지, `yearMonth` 컬럼 보존). 모든 기존 행의 `startDate`/`endDate`는 `yearMonth` 기준 해당 월의 `[monthStart, monthEnd]` 타임스탬프로 백필하여 `GoalsScreen`의 기간 겹침 조회에 누락 없이 노출되게 한다.
    - **복합 목표 포함 `targetType` 백필**: `targetMinutes > 0 AND targetCount > 0 → targetType = 'BOTH'`, `targetCount > 0 AND targetMinutes == 0 → targetType = 'COUNT'`, 그 외 `'DURATION'`.
  - `categories` 테이블: `sortOrder INTEGER NOT NULL DEFAULT 0`, `isArchived INTEGER NOT NULL DEFAULT 0` 추가.
  - `templates` 테이블: `latitude REAL`, `longitude REAL`, `goalId INTEGER`, `sortOrder INTEGER NOT NULL DEFAULT 0` 추가.
  - 신규 테이블 생성: `plan_items` (`index_plan_items_date`), `reflections` (`UNIQUE INDEX index_reflections_period ON reflections(periodType, periodKey)`). (`plan_items.goalId`, `entries.goalId`, `templates.goalId`는 `Goal` 삭제 시 `ON DELETE SET NULL` 정책 적용.)

---

## 6. 상세 개선 방안 목록 (`IMP-01` ~ `IMP-14`)

### `IMP-01`: 목표 기간별·단위별 진행률 산출 정상화 및 다중 목표 키 충돌 해소
- **해결하려는 핵심 문제 및 근거**: `PlannerViewModel.kt:275-280`의 `categoryProgress`가 모든 목표를 `monthlyStats`와만 결합하고 `goal.category`를 Map 키로 사용해 일간/주간 목표에 월간 합계가 표시되며, 동일 카테고리 다중 목표 시 값이 덮어써짐. 또한 `GoalsScreen.kt:232`의 `if (targetMin > 0)` 조건으로 횟수 목표(`targetCount > 0`)의 진행률 바가 아예 그려지지 않음.
- **구체적 개선 방안**:
  - Phase 0 핫픽스로 `categoryProgress`의 키를 `goal.id` (`Map<Long, GoalProgress>`)로 변경하고, `periodType`(`DAILY`/`WEEKLY`/`MONTHLY`/`CUSTOM`)에 맞춰 `dailyStats` / `weeklyStats` / `monthlyStats` / 커스텀 범위에서 집계하도록 분리.
  - `GoalProgress` 데이터 클래스에 `currentMinutes`, `targetMinutes`, `currentCount`, `targetCount`, `progressRatio`를 명시하고 `GoalsScreen`에서 `targetCount > 0`인 목표(시간+횟수 동시 설정된 `targetType = "BOTH"` 복합 목표 포함)에도 진행률 바 및 `N회 / M회 (%)` 텍스트를 렌더링.
  - Phase 1에서 `Goal` 스키마(`targetType` [`DURATION`/`COUNT`/`BOTH`], `periodKey`, `startDate`, `endDate`), `GoalsScreen` 월 겹침 조회(`startDate <= selectedMonthEnd AND endDate >= selectedMonthStart`), 및 `Entry.goalId` 직접 연결로 고도화.
- **기대 효과**:
  - *사용자 편리함 관점*: 일간·주간·월간·횟수 목표의 현재 진행 상황을 별도 암산 없이 한눈에 정확히 확인 가능.
  - *목표 달성 관점*: 왜곡된 진행률로 인한 거짓 달성감/좌절감 제거 및 횟수 기반 습관 목표(물 마시기, 영단어 등)의 실질적 추적 가능.
- **우선순위 및 목표 단계**: `P0 (즉시/기반 필수)` · **Phase 0** (핫픽스) → **Phase 1** (스키마 완성)
- **의존성 및 리스크**: Phase 0은 기존 Room v14 스키마 변경 없이 즉시 수정 가능해 리스크가 매우 낮음. Phase 1 이관 시 기존 `Entry(goalId = null)` 데이터에 대한 카테고리+기간 폴백 매칭 규칙 유지 필요.

---

### `IMP-02`: `PlanItem` 기반 '오늘의 계획(Plan vs Actual)' 및 목표→실행 직접 연결
- **해결하려는 핵심 문제 및 근거**: 앱 정체성이 `Planner`임에도 계획(`PlanItem`) 계층이 없어 `GoalsScreen`에서 목표를 세운 뒤 `MainScreen`에서 실행/기록으로 이어지는 동선이 단절됨(`GoalsScreen.kt:183-259`, `AppDatabase.kt`).
- **구체적 개선 방안**:
  - `plan_items` 테이블 및 `PlanUseCase` 신설.
  - `GoalsScreen` 각 목표 카드에 `[오늘 계획에 추가]` 및 `[▶ 지금 시작]` 액션 버튼 배치.
  - `오늘(Today)` 탭 상단에 `오늘의 계획` 섹션 도입: 일간 목표 자동 제안, 어제 미완료 계획 1탭 이월, 계획 항목에서 원탭 타이머 시작·`+1회` 체크 완료 시 자동으로 `Entry` 생성 및 `planItemId`·`goalId` 연결. 연결된 `Entry` 삭제 시 `PlanItem`을 `PENDING`(`linkedEntryId = null`)으로 원복하고, Undo(`restoreEntry`)로 새 `Entry.id` 발급 시 `PlanItem.linkedEntryId`를 자동 재연결한다.
  - `인사이트 > 일간` 뷰에서 계획 시간/타임블록 대비 실제 수행 시간(`Plan vs Actual` 달성률) 비교 표시.
- **기대 효과**:
  - *사용자 편리함 관점*: 매번 카테고리·메모·목표 시간을 다시 입력하지 않고 오늘 계획에서 1탭으로 실행/기록 완료.
  - *목표 달성 관점*: 추상적 목표를 "오늘 할 일"로 구체화(Implementation Intention)해 실행 전환율과 목표 달성률 대폭 향상.
- **우선순위 및 목표 단계**: `P1 (핵심 개편)` · **Phase 1** (데이터) → **Phase 2** (UI)
- **의존성 및 리스크**: Room v15 마이그레이션(`plan_items`, `Entry.planItemId`, `Goal` 삭제 시 `ON DELETE SET NULL`) 선행 필수. 계획 UI가 과도하게 복잡해지면 진입 장벽이 높아지므로 기본은 단순 체크리스트로 두고 타임블록(시각 지정)은 선택 옵션으로 제공.

---

### `IMP-03`: 목표 페이스(Pace) 진단, 자동 달성 판정·축하 피드백 및 월/주 단위 목표 관리 UI
- **해결하려는 핵심 문제 및 근거**: 목표 대비 현재 속도가 충분한지 판단할 페이스 지표가 없고 `Goal.isCompleted`가 수동 체크박스 전용이며(`GoalsScreen.kt:190-194`), `GoalsScreen`이 `currentYear`/`currentMonth`를 구독하면서도 월 이동 헤더가 없어 다른 달 목표 조회가 불가능함(`GoalsScreen.kt:63-141`).
- **구체적 개선 방안**:
  - `GoalsScreen` 상단에 `◀ YYYY년 M월 ▶` 월 전환 헤더 및 기간 필터 칩(`전체`/`일간`/`주간`/`월간`/`기한`) 추가. 월 조회는 단순 `yearMonth` 문자열 비교가 아닌 `(startDate <= selectedMonthEnd AND endDate >= selectedMonthStart)` 기간 겹침 쿼리를 사용해 `DAILY`/`WEEKLY`/`CUSTOM` 목표도 해당 월에 누락 없이 노출.
  - `GoalProgressUseCase`에서 경과 일수 대비 잔여 일수/잔여 목표량을 계산해 페이스 배지 제공(예: `"순조 +20분"`, `"지연 · 오늘 45분 필요"`, `"달성 완료"`).
  - `autoComplete == true` 목표가 100% 도달 시 자동 완료 상태 전환(`status = "COMPLETED"`, `completedAt` 기록) 및 축하 스낵바/애니메이션 표시. 목표 삭제 시 `Entry`/`PlanItem`/`Template`의 `goalId`는 `ON DELETE SET NULL`로 보존(또는 `ARCHIVED` 소프트 삭제).
- **기대 효과**:
  - *사용자 편리함 관점*: 목표 탭을 떠나지 않고 과거/다음 달 목표를 바로 조회·복제·관리 가능.
  - *목표 달성 관점*: 남은 기간 동안 매일 얼마나 해야 하는지 구체적 수치를 제시해 중도 포기를 방지하고 성취감을 강화.
- **우선순위 및 목표 단계**: `P1 (핵심 개편)` · **Phase 2**
- **의존성 및 리스크**: `IMP-01` 및 `Goal` v15 스키마에 의존. 날짜 경계 계산 시 `Repository.getMonthRange`/`getWeekRange`의 로컬 타임존·DST 계약 준수 필요.

---

### `IMP-04`: `MainScreen` 과밀 해소 (2단계 바텀시트 입력 · 상시 미니 타이머 바 · `EntryCard` 접힘/스와이프 Undo 통일)
- **해결하려는 핵심 문제 및 근거**: `MainScreen.kt:510-973`에 입력 폼 4종+위치+사진+메모+목록이 모두 적층되어 스크롤 피로가 크고, `MainScreen.kt:963`에서 `EntryCard`가 `isSelected = true`로 고정되어 공간 낭비가 심함. 반면 `SwipeToDismissBox` + Undo Snackbar는 `StatsScreen.kt:452-498`에만 존재함.
- **구체적 개선 방안**:
  - `오늘(Today)` 화면에서 거대 고정 입력 폼을 제거하고, 하단 FAB(`[+ 빠른 기록 / 타이머]`) 탭 시 **2단계 모달 바텀시트**(1단: 목표/카테고리+시간/횟수/타이머, 2단: 메모·사진·위치 접힘 영역)로 전환.
  - 타이머 동작 중에는 화면 상단에 **상시 미니 타이머 바**를 고정 노출.
  - `MainScreen`(`오늘`)과 `StatsScreen`(`인사이트`) 모두 `EntryCard` 기본 상태를 접힘(`isSelected = false`, 탭 시 확장; `< 60초` 기록은 `EntryCard.kt:269`에서 `"${durationSeconds}초"` 포맷팅)으로 통일하고, 공통 `SwipeToDismissBox` + 3초 Undo Snackbar(`onRestoreEntry`, `PlanItem.linkedEntryId` 자동 재연결 포함) 컴포넌트로 통합.
- **기대 효과**:
  - *사용자 편리함 관점*: 첫 화면에서 오늘 계획·활성 타이머·기록 내역이 한눈에 들어오며, 실수 삭제 복구 제스처가 앱 전체에서 일관됨.
  - *목표 달성 관점*: 타이머 접근성과 오늘 계획 가시성이 올라가 하루 실행 흐름이 끊기지 않음.
- **우선순위 및 목표 단계**: `P1 (핵심 개편)` · **Phase 2**
- **의존성 및 리스크**: `Navigation Compose` 및 `IMP-02`(`오늘` 탭 IA)와 연계. 기존 바로 입력에 익숙한 사용자를 위해 바텀시트 내 최근 사용 카테고리·템플릿을 최상단에 배치해 탭 수 증가를 방지.

---

### `IMP-05`: 타이머 일시정지/재개, 1분 미만 초단위 보존(`durationSeconds`), 자정 넘김 기간 입력 & 날짜 선택 연동 수정
- **해결하려는 핵심 문제 및 근거**: `PlannerViewModel.kt:545-623`의 `stopTrackingAndSave`에 일시정지가 없고 `minutes = (savedSeconds / 60).toInt()` 및 `if (minutes > 0)` 조건으로 59초 이하 측정이 무음 폐기됨. 또한 `MainScreen.kt:302-315`의 `LaunchedEffect(Unit)`가 `selectedDate` 변경을 반영하지 않아 과거 날짜 선택 후 기간/이벤트 입력 시 오늘 날짜 시각으로 저장되며, `MainScreen.kt:336-339` 및 `EntryEditDialog.kt:465-468`에서 `endTime > startTime` 검사(및 직접 입력 `coerceAtLeast(1)`)로 자정 넘김 입력이 실패함.
- **구체적 개선 방안**:
  - **Phase 0 (Room v14 제약 하 즉시 안전 수정)**:
    - Room v14에는 `Entry.minutes: Int`만 존재해 `minutes = 0` 행을 저장하면 `EntryDao.getHourlyStatsInRange` (`EntryDao.kt:88` `AND minutes > 0`), 차트, 위젯, `ShareScreen.kt:705`(`"0시간 0분 기록"`)에서 누락·왜곡이 발생한다. 따라서 Phase 0에서는 `0분` 행을 DB에 넣지 않고 `< 60초` 중지 시 **사전 폐기 확인 다이얼로그**(`"1분 미만은 저장되지 않습니다 — [계속 측정] / [1분으로 보정 저장(선택)] / [폐기]"`)를 먼저 적용한다.
    - `MainScreen` 시간 입력 상태를 `LaunchedEffect(selectedDate)`로 재바인딩하고, **`MainScreen.kt:336-339` 및 `EntryEditDialog.kt:465-468` 모두**에서 엄격한 **`endTime < startTime`** 조건일 때만 자동 익일(`+1일`) 보정 및 배지 안내를 적용한다(`endTime == startTime`은 0분 유효하지 않은 범위로 거부/안내).
  - **Phase 1 (Room v15 스키마 도입 후 완성)**:
    - `ActiveTimerState` (Wall-Clock Epoch `resumedAtEpochMs` + `accumulatedSeconds` + `status`) 및 `TrackerService` `ACTION_PAUSE`/`ACTION_RESUME` 추가.
    - `Entry.durationSeconds` 도입(`minutes * 60` 백필) 후 **비로소 실제 `< 60초` 초단위 정밀 저장**(`durationSeconds = savedSeconds`, `minutes = savedSeconds / 60`)을 활성화하고, `< 60s` 누락 경로 3종(`EntryDao.getHourlyStatsInRange` `EntryDao.kt:88` `AND minutes > 0` → `AND durationSeconds > 0`, `EntryCard.kt:269` `"${entry.minutes}분"` → `"${durationSeconds}초"`, `CsvExport.kt:14` `PlannerCoreTest` 호환 유지하며 `durationSeconds` 노출) 및 24h 타임라인 스필오버 쿼리를 함께 갱신한다.
- **기대 효과**:
  - *사용자 편리함 관점*: 잠깐 중단 시 타이머 유지, 과거 날짜/야간 활동 입력·수정 오류 제거, 1분 미만 활동 손실 방지.
  - *목표 달성 관점*: 짧은 틈새 실행(초단위)과 심야 학습/운동까지 누락 없이 목표 달성치에 정확히 합산됨.
- **우선순위 및 목표 단계**: `P0 (즉시/기반 필수)` · **Phase 0** (날짜 연동·자정 넘김·`0분` 미저장 사전 확인 다이얼로그) → **Phase 1** (`durationSeconds` 기반 실제 `< 60s` 저장·`EntryDao`/`EntryCard`/`CsvExport` 갱신·`ActiveTimerState`)
- **의존성 및 리스크**: `TrackerService` 알림 액션 호환성 검증 및 `EntryDao` 기존 쿼리/테스트(`tests/date-index.mjs`, `PlannerCoreTest`)와의 정합성 관리 필요(5.2절 테스트 계약 준수).

---

### `IMP-06`: 템플릿 위치 좌표 저장·적용 및 원탭 실행 + 앱 바로가기(`shortcuts.xml`) 딥링크 정상화
- **해결하려는 핵심 문제 및 근거**: `Template.kt:16`에 `locationName`만 있고 위경도가 없어 `MainScreen.kt:475-503`에서 템플릿 선택 시 토스트만 띄우고 위치가 적용되지 않음. `res/xml/shortcuts.xml`의 3개 바로가기(`quick_record`, `view_stats`, `manage_goals`)가 extra/data 분기 없이 `MainActivity`만 실행해 항상 탭 0으로 진입함.
- **구체적 개선 방안**:
  - `Template`에 `latitude`, `longitude`, `goalId`, `sortOrder` 추가. 템플릿 저장/선택 시 위치 좌표(`LocationResult`)와 연결 목표까지 완전 복원하고, `오늘` 탭 템플릿 칩에 `[원탭 즉시 저장]`과 `[타이머 바로 시작]` 퀵 액션을 지원.
  - `shortcuts.xml`의 각 `<intent>`에 표준 딥링크 `android:data` URI(`planner://record`, `planner://stats`, `planner://goals`)를 부여하고 `MainActivity`가 `Navigation Compose`의 `navDeepLink`로 즉시 해당 화면/바텀시트를 열도록 연결.
- **기대 효과**:
  - *사용자 편리함 관점*: 홈 화면 롱클릭 바로가기 및 루틴 템플릿(장소 포함) 실행이 1탭으로 단축됨.
  - *목표 달성 관점*: 장소 기반 루틴(예: 헬스장, 스터디카페)의 반복 기록 마찰이 사라져 습관 정착 지원.
- **우선순위 및 목표 단계**: `P0 (즉시/기반 필수)` · **Phase 0** (바로가기 딥링크) → **Phase 1** (`Template` 좌표 스키마)
- **의존성 및 리스크**: `Navigation Compose` 전환(`IMP-04`/`4.1절`) 이전이라도 Phase 0에서는 `Intent` extra/data 처리로 즉시 바로가기 동작 가능.

---

### `IMP-07`: 점진적 권한 요청 & 첫 실행 목표 온보딩 (`MainActivity`)
- **해결하려는 핵심 문제 및 근거**: `MainActivity.kt:97-106`에서 첫 실행 즉시 알림·캘린더(2)·위치(2) 5개 권한을 일괄 요청해 거부율을 높이며, 초기 목표 설정 온보딩이 없음.
- **구체적 개선 방안**:
  - `MainActivity.onCreate`의 일괄 `startupPermissionLauncher.launch` 제거.
  - `onboardingCompleted == false`일 때 3단계 온보딩 플로우(가치 소개 → 첫 목표/카테고리 빠른 생성 → 저녁 리마인더 시각 설정 및 알림 권한 맥락 요청) 실행.
  - 위치(`ACCESS_FINE_LOCATION`/`COARSE_LOCATION`) 및 캘린더(`READ_CALENDAR`/`WRITE_CALENDAR`) 권한은 사용자가 실제로 지도/위치 첨부 또는 캘린더 연동을 켤 때 사전 설명 다이얼로그 후 요청.
- **기대 효과**:
  - *사용자 편리함 관점*: 첫 진입 거부감 및 권한 팝업 피로도 대폭 감소, 권한 허용률 상승.
  - *목표 달성 관점*: 설치 직후 첫 목표를 세우고 리마인더까지 설정한 상태로 시작해 Day-1 활성도 및 잔존율 상승.
- **우선순위 및 목표 단계**: `P1 (핵심 개편)` · **Phase 2**
- **의존성 및 리스크**: `DataStore`(`IMP-08`) 선행 필요. 기존 설치 사용자의 업그레이드 시 온보딩이 강제되지 않도록 `entries` 또는 `goals`가 이미 존재하는 경우 `onboardingCompleted = true`로 자동 마이그레이션.

---

### `IMP-08`: 전용 설정 화면 분리 및 `DataStore` 영속화 (다크 모드 초기화 버그 포함)
- **해결하려는 핵심 문제 및 근거**: `MainActivity.kt:109`에서 `isDarkMode`가 `rememberSaveable`로만 관리되어 앱 재시작 시 항상 다크 모드로 초기화됨. `SettingsDialog.kt` 및 `planner_settings`/`gps_prefs`/`calendar_prefs`에 설정이 파편화되어 있음.
- **구체적 개선 방안**:
  - Phase 0 핫픽스로 `isDarkMode` 상태를 즉시 `SharedPreferences`에 임시 저장해 재실행 초기화 버그 해결.
  - Phase 1에서 Jetpack `DataStore`(`UserPreferences`)로 모든 설정(`themeMode`, `gpsDefaultEnabled`, `reminderEnabled`, `reminderHour`, `reminderMinute`, `streakProtectionEnabled`, `defaultCalendarId`, `onboardingCompleted`)을 통합 이전.
  - Phase 2에서 `SettingsDialog`를 전용 `SettingsScreen`(`route: "settings"`)으로 승격해 테마(시스템/라이트/다크), 권한 대시보드, 알림, 카테고리/템플릿, 캘린더/Wear 연동, JSON/CSV 백업·복원을 체계적으로 배치.
- **기대 효과**:
  - *사용자 편리함 관점*: 라이트/다크 테마가 영구 유지되며 모든 환경설정을 한 화면에서 직관적으로 탐색·변경 가능.
  - *목표 달성 관점*: 리마인더·스트릭 보호·캘린더 연동 등 지속성 보조 장치를 사용자가 놓치지 않고 관리 가능.
- **우선순위 및 목표 단계**: `P0 (즉시/기반 필수)` · **Phase 0** (다크모드 저장) → **Phase 1** (`DataStore`) → **Phase 2** (전용 화면)
- **의존성 및 리스크**: 기존 `SharedPreferences` 3개 파일의 키를 `DataStore` 초기화 시 1회 이관하는 마이그레이션 유틸 필요.

---

### `IMP-09`: 통계 단위 분리(시간 vs 횟수), `HeatmapCalendar` 월 기준 버그 수정, 24시간 타임라인(`DailyClockView` 대체) & 주간/월간 회고(`Reflection`) 도입
- **해결하려는 핵심 문제 및 근거**: `StatsScreen.kt:508, 541`과 `StatsCalendars.kt:131, 151`에서 `totalMinutes + totalCount`를 단순 합산해 통계가 왜곡되고, `StatsCalendars.kt:127, 144`가 `year`/`month` 없이 `minOfOrNull { it.date }`로 월을 추정함. `DailyClockView.kt:40-88`은 12시간 시계(`hourOfDay % 12`)로 오전/오후가 겹쳐 보임. 또한 주간/월간 회고 기능이 부재함.
- **구체적 개선 방안**:
  - Phase 0에서 `StatsScreen` 주간 스택바 및 `HeatmapCalendar`의 시간(`DURATION`) vs 횟수(`COUNT`) 지표 분리(세그먼트 토글 또는 별도 지표 카드), `HeatmapCalendar(year, month, monthlyDailyStats)` 시그니처 수정으로 정확한 월 달력 렌더링.
  - Phase 2에서 `DailyClockView`를 **24시간 수직 타임라인 + 계획 대비 실행 오버레이**로 교체하고(`EntryDao` 스필오버 쿼리 `(date >= :dayStart AND date <= :dayEnd) OR (startTime > 0 AND startTime < :dayEnd AND endTime > :dayStart)` 및 `EntryDao.getHourlyStatsInRange` `durationSeconds > 0` 반영으로 자정 넘김·`< 60초` 기록 누락 방지), `Reflection` 엔티티 기반 주간/월간 회고 작성 카드 및 다음 주기 목표 보정 제안 UI 추가.
- **기대 효과**:
  - *사용자 편리함 관점*: 오전/오후 시간대 충돌 없이 하루 시간 분포를 정확히 파악하고, 왜곡 없는 깔끔한 차트 제공.
  - *목표 달성 관점*: 시간/횟수별 패턴 분석과 주기적 회고를 통해 실패 원인을 교정하고 다음 주/다음 달 목표 달성률 개선.
- **우선순위 및 목표 단계**: `P0 (즉시/기반 필수)` · **Phase 0** (단위 분리·히트맵 수정) → **Phase 2** (24h 타임라인·회고)
- **의존성 및 리스크**: `Reflection` 테이블(Room v15) 선행 필요. 기존 12시간 시계를 선호하는 소수 사용자를 위해 필요 시 24시간 타임라인을 기본으로 하되 요약 시간대 블록 가독성을 최우선으로 설계.

---

### `IMP-10`: `MapScreen` 클러스터링·기간 동기화·장소별 목표/시간 인사이트 강화
- **해결하려는 핵심 문제 및 근거**: `MapScreen.kt:94-120`의 `WEEK`/`MONTH` 필터가 지도 내 날짜 이동 UI 없이 타 탭 상태에 종속되어 있고, 동일/인접 좌표 다수 기록 시 핀이 겹쳐 선택·파악이 어려움.
- **구체적 개선 방안**:
  - `MapScreen`을 `인사이트 > 장소` 서브뷰로 통합하고, 상단에 독립적인 기간 선택기(`전체`/`이번 주`/`이번 달` + `◀ ▶` 날짜 이동) 추가.
  - `osmdroid` 마커 클러스터링(근접 반경 내 기록 묶음 배지: `N건 · X시간 Y분`) 적용 및 클러스터 탭 시 해당 장소 기록 리스트/장소별 카테고리 비율 요약 시트 표시.
  - `[이 장소에서 새 기록/타이머 시작]` 버튼 유지·강화.
- **기대 효과**:
  - *사용자 편리함 관점*: 겹친 핀 탐색 스트레스 해소 및 다른 탭을 오가지 않고도 기간별 장소 탐색 가능.
  - *목표 달성 관점*: "어디에서 목표 달성/집중이 가장 잘 되는가"(예: 집 vs 도서관 vs 카페) 환경 인사이트 제공.
- **우선순위 및 목표 단계**: `P2 (확장·고도화)` · **Phase 2** (IA 통합) / **Phase 3** (클러스터링·장소 인사이트 고도화)
- **의존성 및 리스크**: `osmdroid-android:6.1.18` 환경에서 대량 마커 클러스터링 시 메인 스레드 부하를 피하기 위해 백그라운드 좌표 버킷팅(그리드/거리 클러스터) 적용 필요.

---

### `IMP-11`: `InactivityCheckWorker` 정확 시각 스케줄링 + `checkAndNotifyGoalReminder` 버그 수정 + 목표 페이스/스트릭 보호 알림
- **해결하려는 핵심 문제 및 근거**: `PlannerViewModel.kt:816-851`의 `checkAndNotifyGoalReminder()`가 `yearMonth` 필터 없이 `getAllGoals()` 전체를 가져와 초기 `monthlyStats.value`와 비교해 오알림 위험이 있으며, `InactivityCheckWorker.kt:27-30`는 24시간 주기 실행에 `HOUR_OF_DAY < targetHour` 체크만 있어 설정 시각 이전에 깨어나면 그날 알림이 누락됨.
- **구체적 개선 방안**:
  - `checkAndNotifyGoalReminder()`를 현재 활성 기간(`yearMonth`/주간/일간) 목표만 정확한 범위 쿼리(`suspend` 직접 조회)와 비교하도록 수정.
  - `InactivityCheckWorker`를 `OneTimeWorkRequest` 정확 시각 지연 스케줄링(다음 `reminderHour:reminderMinute`까지 `initialDelay` 계산 → 실행 완료 후 다음 날 동일 시각 재예약) 구조로 전환.
  - 목표별 맞춤형 넛지(예: `"주간 운동 목표까지 30분 남았어요"`) 및 스트릭 보호 알림(`streakProtectionEnabled == true`일 때 저녁 마감 전 당일 미기록 시 알림) 추가, 알림 클릭 시 해당 목표/기록 딥링크(`planner://goal/{id}`) 연결.
- **기대 효과**:
  - *사용자 편리함 관점*: 엉뚱한 과거 목표 오알림 제거 및 사용자가 지정한 시각에 정확히 도착하는 신뢰할 수 있는 알림.
  - *목표 달성 관점*: 연속 기록(스트릭) 끊김 방지 및 잔여 목표량 기반의 적시 행동 촉발.
- **우선순위 및 목표 단계**: `P1 (핵심 개편)` · **Phase 0** (리마인더 로직 버그 수정) → **Phase 3** (정확 시각 스케줄러·페이스/스트릭 넛지)
- **의존성 및 리스크**: Doze 모드에서 `WorkManager` `OneTimeWorkRequest` 약간의 지연은 허용 범위이나, 사용자가 리마인더 시각을 변경할 때마다 `ExistingWorkPolicy.REPLACE`로 즉시 재스케줄링 필수.

---

### `IMP-12`: 홈 위젯(`GoalWidgetProvider`) 고도화 및 Wear OS(`WearApp`/`WearService`) 확장·동기화·클록 오차·자정 경계 수정
- **해결하려는 핵심 문제 및 근거**: `GoalWidgetProvider.kt:44-65`는 `widget_goal_progress` 뷰에 진행률 대신 `"갱신: MM/dd HH:mm"`만 표시하고 `widget_title` 클릭만 지원함. `WearApp.kt:86-131`은 `COUNT`/`EVENT` 유형 및 목표 진행률 표시가 없고, `WearDataManager.kt:58`과 `WearApp.kt:45`는 기기 로컬 `SystemClock.elapsedRealtime()`을 교환해 폰↔워치 클록 오차가 발생함. 또한 `app/.../WearService.kt:153-155, 226-227`은 워치 기록 저장 후 클라우드 동기화(`PlannerViewModel.kt:931-986` `scheduleSync`, AS-IS에 `CloudSyncWorker` 부재) 및 위젯 갱신을 누락하며, `PlannerViewModel.kt:229-235`가 `init` 시점의 `todayRange`를 1회 고정 캡처해 자정 경과 시 워치 오늘 시간이 전날 값으로 고착됨.
- **구체적 개선 방안**:
  - **홈 위젯(`GoalWidgetProvider`)**: 오늘 핵심 목표 달성률(분/횟수), 활성 타이머 경과 시간/일시정지 상태, 오늘/이번 달 `SUM(durationSeconds)` 요약 표시 및 `[타이머 시작]`/`[빠른 기록]`/`[목표 보기]` 영역별 딥링크 `PendingIntent` 연결(장기적으로 Jetpack Glance 전환 검토).
  - **Wear OS & 클록 오차 제거**: `WearApp`에 `entryType`(`DURATION`/`COUNT`/`EVENT`)별 입력 화면(횟수 `+1/-1` 칩, 이벤트 원탭) 및 오늘 목표 달성률·스트릭 요약 카드 추가, `ActivityTileService`·`TodayTimeComplicationService`에 목표 진행률 연동. `/tracking_state` 페이로드를 `start_elapsed` 대신 Wall-Clock Epoch(`resumedAtEpochMs` + `accumulatedSeconds` + `status`)로 전환해 폰↔워치 클록 오차 제거.
  - **단계적 연쇄 동기화 & 자정 경계 수정**:
    - **Phase 0**: `PlannerViewModel.kt:229-235`를 자정 경과 시 자동 갱신되는 `currentDayStartFlow` 구독으로 변경하고, `app/.../WearService.kt` 저장 후 `GoalWidgetProvider` 브로드캐스트 갱신을 우선 연결.
    - **Phase 1**: `SyncManager` 및 `CloudSyncWorker` 추출 완료 직후 `app/.../WearService.kt` 저장 경로에서 `CloudSyncWorker` 클라우드 연쇄 동기화 트리거를 활성화.
- **기대 효과**:
  - *사용자 편리함 관점*: 앱을 열지 않고도 홈 화면과 손목에서 즉시 타이머 제어·횟수 체크·진행률 확인 가능(폰↔워치 타이머 시간 불일치 해소).
  - *목표 달성 관점*: 폰·워치·위젯 어디서 기록해도 목표 진행률과 클라우드 피드가 즉시 일치해 다중 기기 환경에서도 끊김 없는 습관 유지.
- **우선순위 및 목표 단계**: `P1 (핵심 개편)` · **Phase 0** (자정 경계·Wear→Widget 브로드캐스트) → **Phase 1** (Wear→`CloudSyncWorker` 연쇄·Wall-Clock Epoch 전환) → **Phase 3** (위젯·Wear 기능 확장)
- **의존성 및 리스크**: `wear/build.gradle.kts`의 `DataLayer` 페이로드 스키마 확장 시 폰/워치 간 하위 호환성(`optString`/`optInt` 기본값 및 구버전 `start_elapsed` 폴백) 유지 필수.

---

### `IMP-13`: 공유 공간(`ShareScreen` + `CloudService`) 이모지 반응 UI, `SharedEntry` 정합성, 그룹 목표 챌린지, `firestore.rules` 개정 & FCM 단일화
- **해결하려는 핵심 문제 및 근거**: `CloudService.addReaction`과 `firestore.rules:33-38`이 이미 존재하나 `ShareScreen.kt` `FeedItemCard`에 반응 버튼 UI가 없음. `SharedEntry`에 `entryType`/`count`가 없어 `ShareScreen.kt:705`에서 횟수/이벤트 기록이 `"0시간 0분 기록"`으로 표시됨. `CloudService.writeEntry` (`CloudService.kt:202-206`) 업데이트 시 `locationName`이 누락되고 `firestore.rules:42-44`의 `.hasOnly(...)` allowlist가 `locationName` 및 확장 필드를 차단하며 `/groups/{groupId}/goals` 규칙이 없음. 또한 `AndroidManifest.xml:61-75`에 `FcmService`와 `PlannerFirebaseMessagingService`가 중복 등록됨.
- **구체적 개선 방안**:
  - **Phase 0 (코드 정리)**: `FcmService.kt` 제거 및 `AndroidManifest.xml` 중복 선언 삭제로 `PlannerFirebaseMessagingService.kt` 단일화.
  - **Phase 3 (규칙 선행 배포 후 원자적 반영)**:
    1. **선행 보안 규칙·검증 배포**: `firestore.rules`의 `/groups/{groupId}/entries/{entry}` `update` allowlist에 `locationName`, `entryType`, `count`, `durationSeconds`, `updatedAt`, `goalProgressSnapshot` 추가 + `/groups/{groupId}/goals/{goalId}` 읽기/쓰기 보안 규칙 신설 + `tests/firestore.mjs` 에뮬레이터 회귀 테스트 검증 및 배포.
    2. **클라이언트 일괄 반영**: `CloudService.writeEntry` (`CloudService.kt:202-206`) 업데이트 맵에 `locationName` 및 확장 필드 포함, `SharedEntry` 확장, `ShareScreen` 피드 카드 유형별 포맷(`"3회 완료"`, `"이벤트 기록"`, `"45초 기록"` 등) 및 `FeedItemCard` 이모지 반응 바(`👍 🔥 👏 💪`) 연결, 그룹 주간 목표 챌린지 요약 카드 신설, `/users/{uid}/fcmTokens` 토큰 저장 구현.
- **기대 효과**:
  - *사용자 편리함 관점*: 횟수·이벤트 기록의 어색한 `"0시간 0분"` 오표기 제거, 피드 내 원탭 응원 가능, 중복 FCM 서비스 정리.
  - *목표 달성 관점*: 그룹 멤버 간 상호 반응(사회적 지지)과 그룹 주간 목표 공유를 통한 책임감·지속성 강화.
- **우선순위 및 목표 단계**: `P2 (확장·고도화)` · **Phase 0** (FCM 중복 제거만 수행) → **Phase 3** (`firestore.rules` + `tests/firestore.mjs` 선행 배포 후 `CloudService.writeEntry` `locationName`·`SharedEntry`·반응 UI·그룹 챌린지 일괄 반영)
- **의존성 및 리스크**: `firestore.rules:42-44`의 allowlist 배포 전 `CloudService.writeEntry`에 `locationName`이나 신규 필드 쓰기 코드를 배포하면 `PERMISSION_DENIED`가 발생하므로, 반드시 **Phase 3에서 보안 규칙(`firestore.rules`) + `tests/firestore.mjs` 검증·배포를 먼저 완료한 뒤** `CloudService.writeEntry`와 클라이언트 UI를 배포해야 함.

---

### `IMP-14`: `AppDatabase` v15+ 마이그레이션, `BackupCodec` v3 확장, `CsvExporter` 중복 제거, `PlannerViewModel` 책임 분리 & 기존 테스트 계약 보존
- **해결하려는 핵심 문제 및 근거**: `PlannerViewModel.kt`가 1,004줄 단일 거대 클래스로 UI·타이머·통계·목표·동기화·알림 책임을 모두 떠안고 있음. `BackupCodec.kt` v2가 `categories`·`templates`를 백업에서 누락하고 `ExportViewModel.importDataFromJson` (`ExportViewModel.kt:184-193`)은 `@Insert(ABORT)`로 충돌 시 전체 실패함. `CsvExport.kt`와 미사용 `CsvExporter.kt`가 중복 존재함. 또한 향후 Room 스키마 변경 시 `tests/date-index.mjs`, `BackupCodecTest.kt`, `PlannerCoreTest.kt`의 기존 검증 계약을 깨뜨리지 않아야 함.
- **구체적 개선 방안**:
  - `AppDatabase` v14 → v15 `MIGRATION_14_15` 구현:
    - `Entry.durationSeconds = minutes * 60` 백필, `EntryDao.getHourlyStatsInRange` (`EntryDao.kt:88`) `durationSeconds > 0` 및 24h 스필오버 쿼리 정비.
    - `Goal` 재설계 이관: `MONTHLY`만 `periodKey = yearMonth`, 레거시 `DAILY`/`WEEKLY`는 `yearMonth`를 `periodKey`에 맹목 복사하지 않고 `startDate`/`endDate`를 해당 월 범위로 백필 + `yearMonth` 호환 컬럼 유지, `targetMinutes > 0 && targetCount > 0 → targetType = 'BOTH'` 백필, `Goal` 삭제 시 `ON DELETE SET NULL` 적용.
    - `CategoryDao` 쿼리 분리(`getActiveCategories()` vs `getAllCategoriesIncludingArchived()`), `Template` 확장, `plan_items`·`reflections` 생성 및 `MigrationTestHelper` 기반 단위 테스트 추가.
  - `BackupCodec` v3 및 복원 충돌 해결: `Goal` 생성자(`yearMonth` + 기본값) 및 `BackupCodec.decode(json): Pair<List<Entry>, List<Goal>>` 기존 시그니처를 유지해 `BackupCodecTest.kt:8, 13, 17` 100% 호환을 보장하고, `BackupCodec.decodeV3(json): BackupDataV3`를 별도 신설. `ExportViewModel.importDataFromJson`은 기본 6개·기존 `categories`를 `name`(`key`) 기준 업서트한 뒤 `categories → goals → templates → entries → plan_items → reflections` 위상 정렬 순서로 삽입하고 ID 리매핑 테이블로 FK를 재연결.
  - 미사용 `CsvExporter.kt` 삭제 및 `CsvExport.kt` 단일화(`CsvExport.kt:14` `< 60초` `durationSeconds` 노출, `PlannerCoreTest.csvQuotesFreeText` 계약 유지).
  - `PlannerViewModel`을 `TrackingManager`, `GoalProgressUseCase`, `PlanUseCase`, `InsightsUseCase`, `SyncManager`로 책임 분리.
  - `tests/date-index.mjs` 계약(`CREATE INDEX IF NOT EXISTS index_entries_date ON entries(date)` 및 `EntryDao.getStatsInRange` 패턴)을 보존하거나 초단위 집계 DAO 메서드 분리/테스트 동기 갱신으로 회귀 방지.
- **기대 효과**:
  - *사용자 편리함 관점*: 기기 변경·백업 복원 시 커스텀 카테고리, 템플릿, 계획, 회고가 모두 안전하게 이관됨.
  - *목표 달성 관점*: 향후 목표·계획·회고·동기화 기능을 빠르게 고도화할 수 있는 안정적 테스트·아키텍처 기반 확보.
- **우선순위 및 목표 단계**: `P0 (즉시/기반 필수)` · **Phase 0** (`CsvExporter` 정리) → **Phase 1** (v15 마이그레이션·UseCase 분리·`BackupCodec` v3)
- **의존성 및 리스크**: Room 스키마 변경 시 기존 사용자 데이터 유실 리스크가 가장 크므로, v14→v15 마이그레이션 SQL에 `DEFAULT` 값과 `UPDATE` 백필을 빠짐없이 작성하고 실제 v14 DB 픽스처로 검증해야 함.

---

## 7. 단계별 개편 로드맵 및 의사결정 매트릭스

### 7.1 Phase별 실행 로드맵 (Phase 0 → Phase 1 → Phase 2 → Phase 3)

#### Phase 0: 신뢰성·정합성 즉시 수정 (Quick Wins & Core Fixes)
- **목표**: 스키마 대규모 변경 없이 현재 앱에서 사용자를 오도하거나 데이터를 유실시키는 치명적 버그를 최우선 제거한다.
- **포함 항목**:
  - `IMP-01` (핫픽스): `PlannerViewModel.categoryProgress`를 기간별(`DAILY`/`WEEKLY`/`MONTHLY`)·`goal.id` 키로 분리, `GoalsScreen` 횟수 목표·복합 목표 진행률 바 표시
  - `IMP-08` (일부): `isDarkMode` `SharedPreferences` 즉시 영속화
  - `IMP-05` (일부): `MainScreen` `LaunchedEffect(selectedDate)` 날짜 재바인딩, `MainScreen.kt:336-339` 및 `EntryEditDialog.kt:465-468` 엄격한 `endTime < startTime` 자정 넘김 보정(`endTime == startTime` 0분 범위 거부), **1분 미만 중지 시 `0분` 행 DB 저장 없이 사전 폐기 확인 다이얼로그(계속 측정 / 1분 보정 저장 / 폐기)** 적용
  - `IMP-09` (일부): `StatsScreen`·`HeatmapCalendar`의 `totalMinutes + totalCount` 혼합 제거, `HeatmapCalendar(year, month)` 월 기준 버그 수정
  - `IMP-06` (일부): `shortcuts.xml` + `MainActivity` 딥링크/Extra 라우팅 정상화
  - `IMP-11` (일부): `checkAndNotifyGoalReminder()` 현재 월/유효 목표 필터링 및 정합성 수정
  - `IMP-12` (일부): `PlannerViewModel.kt:229-235` 자정 경계 `todayRange` 재구독 + `app/.../WearService.kt` 저장 후 `GoalWidgetProvider` 브로드캐스트 호출 (Wear→Cloud 연쇄는 `SyncManager`/`CloudSyncWorker` 추출 후 Phase 1에서 연결)
  - `IMP-13`/`IMP-14` (정리): `CsvExporter.kt` 삭제, `FcmService.kt` 중복 제거 (`CloudService.writeEntry` `locationName` 수정은 `firestore.rules` allowlist 선행 배포를 위해 Phase 3으로 이관)
- **진입/완료 기준 (Exit Criteria)**: 기존 `PlannerCoreTest`, `BackupCodecTest`, `tests/date-index.mjs`, `tests/firestore.mjs` 전부 통과 + 일간/주간/횟수 목표 진행률 및 날짜·테마·히트맵·자정 워치 버그 재현 불가 확인.

#### Phase 1: 데이터·목표 루프 기반 재설계 (Foundation & Schema v15)
- **목표**: `Plan–Do–Review` 루프와 초단위 측정·일시정지·클록 동기화·설정 영속화를 지탱할 데이터/도메인 레이어를 구축한다.
- **포함 항목**:
  - `IMP-14` (핵심): `AppDatabase` v14→v15 마이그레이션(`Entry.durationSeconds/goalId/planItemId/updatedAt`, `Goal` 재설계[`DAILY`/`WEEKLY` `yearMonth` 안전 백필, `targetType = 'BOTH'` 포함, `ON DELETE SET NULL`], `CategoryDao` 활성/아카이브 쿼리 분리, `Template` 확장, `plan_items`·`reflections`), `BackupCodec` v3(`decode` `Pair` 호환 유지 + `decodeV3` + 카테고리 업서트/위상 정렬/ID 리매핑), `PlannerViewModel` 5개 도메인 매니저/UseCase(`SyncManager`/`CloudSyncWorker` 포함) 분리
  - `IMP-05` (완성): `ActiveTimerState`(Wall-Clock Epoch `resumedAtEpochMs` + `accumulatedSeconds` + `status`) + `TrackerService` 일시정지/재개 + **Room v15 기반 실제 `< 60초` 초단위 정밀 저장 활성화** + `EntryDao.getHourlyStatsInRange`(`durationSeconds > 0`)·스필오버 쿼리·`EntryCard.kt:269`·`CsvExport.kt:14` 갱신 및 `SUM(durationSeconds)` 단일 집계 파이프라인
  - `IMP-12` (중반): `SyncManager`/`CloudSyncWorker` 추출 완료에 따라 `app/.../WearService.kt` → `CloudSyncWorker` 연쇄 동기화 연결 및 Wear DataLayer Wall-Clock Epoch 페이로드 전환
  - `IMP-06` (완성): `Template` 좌표(`latitude`/`longitude`/`goalId`) 저장
  - `IMP-08` (중반): `UserPreferences` `DataStore` 통합 이관
- **진입/완료 기준 (Exit Criteria)**: Phase 0 완료 → Room v14→v15 무손실 마이그레이션 테스트 통과, `BackupCodec` v1/v2/v3 왕복 및 충돌 복원 테스트 통과, `tests/date-index.mjs`·`BackupCodecTest`·`PlannerCoreTest` 통과.

#### Phase 2: 화면 IA 및 핵심 UX 개편 (UX & IA Redesign)
- **목표**: 4탭 코어 IA + 전용 설정 화면으로 화면을 전면 개편하여 사용자 체감 편리함과 목표-실행 연결을 완성한다.
- **포함 항목**:
  - **공통 인프라**: `Navigation Compose` 전환 및 딥링크 URI(`planner://...`) 일원화
  - `IMP-07`: 3단계 온보딩 및 점진적 맥락 권한 요청
  - `IMP-08` (완성): 전용 `SettingsScreen` 분리
  - `IMP-02`: `오늘(Today)` 탭 내 `오늘의 계획(PlanItem)` + 목표→실행 직접 연결
  - `IMP-04`: 2단계 모달 바텀시트 입력 + 상시 미니 타이머 바 + 접힘 `EntryCard` 및 통합 스와이프 Undo
  - `IMP-03`: `GoalsScreen` 월 전환 헤더·기간 필터·페이스 배지·자동 달성 축하 피드백
  - `IMP-09` (완성): `인사이트` 24시간 수직 타임라인 + 주간/월간 `Reflection` 회고 카드
  - `IMP-10` (일부): `MapScreen`을 `인사이트 > 장소` 서브뷰로 통합 및 독립 기간 필터 적용
- **진입/완료 기준 (Exit Criteria)**: Phase 1 완료 → 5대 핵심 사용자 여정 E2E 시나리오(온보딩, 계획→타이머 일시정지→초단위 저장, 목표→계획→자동달성, 24h 타임라인+회고, 설정 영속화) UI 검증 통과.

#### Phase 3: 멀티 서피스 & 소셜 고도화 (Ecosystem & Social Polish)
- **목표**: 알림·위젯·Wear OS·그룹 소셜·장소 인사이트를 완성해 장기 리텐션과 일상 밀착도를 극대화한다.
- **포함 항목**:
  - `IMP-11` (완성): `WorkManager` 정확 시각 스케줄링 + 목표 페이스/스트릭 보호 알림
  - `IMP-12` (완성): `GoalWidgetProvider` 목표 진행률·활성 타이머·직접 실행 딥링크 고도화, `WearApp` `COUNT`/`EVENT`·목표 달성률·Tile/Complication 확장
  - `IMP-13` (완성): **원자적 선행 배포 순서 준수** — ① `firestore.rules` allowlist 확장 및 `/groups/{groupId}/goals` 규칙 + `tests/firestore.mjs` 에뮬레이터 검증·선행 배포 → ② `CloudService.writeEntry` (`locationName`·신규 필드 일관 기록) + `SharedEntry` 유형/횟수 정합성 + `ShareScreen` 이모지 반응 UI + 그룹 목표 챌린지 + FCM 토큰 저장 반영
  - `IMP-10` (완성): `MapScreen` 마커 클러스터링 및 장소별 투자 시간/목표 인사이트
- **진입/완료 기준 (Exit Criteria)**: Phase 2 완료 → Firebase 에뮬레이터 `tests/firestore.mjs` 전 항목 통과, 폰↔워치 실기기 동기화 및 자정 경과 리셋 검증, 위젯 딥링크/갱신 검증 완료.

---

### 7.2 의사결정 매트릭스 (Impact vs Effort / Risk & 착수 권고 순서)

| 착수 순서 | ID | 개선 과제 요약 | 목표 단계 | 우선순위 | 편의성 영향 | 목표달성 영향 | 구현 난이도 | 리스크 | 핵심 선행 의존성 |
|---|---|---|---|---|---|---|---|---|---|
| **1** | `IMP-01` | 목표 기간/횟수 진행률 정상화 & 키 충돌 해소 | Phase 0→1 | **P0** | 상 | **최상** | 하(P0) / 중(P1) | 낮음 | 없음(Phase 0 즉시 착수) |
| **2** | `IMP-05` | 일시정지·`<60s` 보존(`durationSeconds`)·날짜/자정 넘김 수정 | Phase 0→1 | **P0** | **최상** | 상 | 중 | 중 | Phase 1: Room v15 + `date-index.mjs` 계약 |
| **3** | `IMP-08` | 테마 영속화(`DataStore`) & 전용 설정 화면 분리 | Phase 0→1→2 | **P0** | 상 | 중 | 하~중 | 낮음 | Phase 1: 기존 `SharedPreferences` 이관 |
| **4** | `IMP-06` | 템플릿 위치 좌표 반영 & 바로가기 딥링크 정상화 | Phase 0→1 | **P0** | 상 | 중 | 하 | 낮음 | Phase 1: `Template` v15 |
| **5** | `IMP-14` | Room v15, `BackupCodec` v3, `CsvExporter` 정리, VM 분리, 테스트 보존 | Phase 0→1 | **P0** | 중 | 상 | **상** | **중상** | 마이그레이션·테스트 동시 검증 필수 |
| **6** | `IMP-02` | `PlanItem` '오늘의 계획' & 목표→실행 직접 연결 | Phase 1→2 | **P1** | 상 | **최상** | 중상 | 중 | `IMP-01`, `IMP-14` (v15) |
| **7** | `IMP-04` | `MainScreen` 과밀 해소 (바텀시트·미니타이머·통합 Undo) | Phase 2 | **P1** | **최상** | 상 | 중상 | 중 | `Navigation Compose`, `IMP-05` |
| **8** | `IMP-03` | 목표 페이스 진단·자동 달성 피드백·월 전환 UI | Phase 2 | **P1** | 상 | **최상** | 중 | 낮음 | `IMP-01`, `IMP-14` |
| **9** | `IMP-07` | 점진적 권한 요청 & 첫 실행 목표 온보딩 | Phase 2 | **P1** | 상 | 상 | 중 | 낮음 | `IMP-08` (`DataStore`) |
| **10** | `IMP-09` | 차트 단위 분리·히트맵 수정·24h 타임라인·주간 회고 | Phase 0→2 | **P0/P1** | 상 | 상 | 중 | 낮음 | Phase 2: `Reflection` v15 |
| **11** | `IMP-11` | 정확 시각 리마인더·목표 알림 버그 수정·스트릭 보호 | Phase 0→3 | **P1** | 중 | **최상** | 중 | 중 | `IMP-08`, `IMP-03` |
| **12** | `IMP-12` | 위젯 고도화 + Wear 유형/목표 확장 + Wall-Clock·자정·Cloud 동기화 | Phase 0→1→3 | **P1** | **최상** | 상 | **상** | 중 | `IMP-14` (`SyncManager`/`CloudSyncWorker`), Wear 페이로드 호환성 |
| **13** | `IMP-13` | 공유 반응 UI·`writeEntry`/`SharedEntry`·그룹 목표·`firestore.rules`·FCM 통합 | Phase 0→3 | **P2** | 중 | 상 | 중상 | **중상** | Phase 3에서 `firestore.rules` + `tests/firestore.mjs` 선행 배포 후 클라이언트 반영 |
| **14** | `IMP-10` | `MapScreen` 인사이트 통합·클러스터링·장소 인사이트 | Phase 2→3 | **P2** | 중 | 중 | 중 | 낮음 | `IMP-04`/`Navigation Compose` |

---

### 7.3 차기 구현 스프린트 즉시 착수 가이드 (Go / No-Go 체크리스트)
1. **Sprint 1 (Phase 0 착수 — 즉시 실행 가능)**: 데이터 스키마 변경 없이 `IMP-01`(진행률 계산), `IMP-05`(날짜 연동·`MainScreen`/`EntryEditDialog` `endTime < startTime` 자정 넘김·`< 60초` `0분` 미저장 사전 확인 다이얼로그), `IMP-08`(다크모드 저장), `IMP-09`(차트 단위 분리·히트맵 월 기준), `IMP-06`(바로가기 딥링크), `IMP-11`(리마인더 월 필터), `IMP-12`(자정 경계·Wear→Widget 브로드캐스트), `IMP-13`/`14`(중복 `CsvExporter`·`FcmService` 제거)를 일괄 패치하여 **체감 신뢰도를 1주 내 정상화**한다.
2. **Sprint 2 (Phase 1 기반 확정)**: `AppDatabase` v15 마이그레이션(`DAILY`/`WEEKLY` 안전 이관·`BOTH`·`ON DELETE SET NULL`), `CategoryDao` 쿼리 분리, `Entry.durationSeconds` 기반 실제 `< 60초` 저장 및 `EntryDao`/`EntryCard`/`CsvExport` 갱신, `BackupCodec` v3(`decode` 호환+충돌 해결), `DataStore`, `PlannerViewModel` 책임 분리(`SyncManager`/`CloudSyncWorker` 및 Wear→Cloud·Wall-Clock Epoch 전환 포함)와 4개 테스트 스위트(`PlannerCoreTest`, `BackupCodecTest`, `tests/date-index.mjs`, `tests/firestore.mjs`) 통과를 게이트로 삼는다.
3. **Sprint 3~4 (Phase 2 UX 개편 → Phase 3 생태계 확장)**: `Navigation Compose` 4탭 IA 전환을 기준으로 `오늘(계획+바텀시트+일시정지)` → `목표(페이스+자동달성)` → `인사이트(24h 스필오버+회고+장소)` → `함께`(`firestore.rules` + `tests/firestore.mjs` 선행 배포 후 `CloudService.writeEntry` `locationName`/신규 필드 + 반응 UI + 그룹 목표 반영)/`위젯`/`워치`/`알림` 순으로 점진 출시한다.
