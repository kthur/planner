# Planner 모던 UX 업데이트 계획안 (Modern & Refined Design Refresh)

> **문서 성격**: 현재 구현된 4탭 IA 및 Room v16 / Phase 1 안정화 코드베이스(`com.planner.tracker` + `:wear` + 홈 위젯)를 대상으로, **세련되고 모던한 시각 언어·디자인 시스템·모션·인터랙션·접근성·멀티 서피스 경험**으로 한 단계 끌어올리기 위한 UX/UI 업데이트 실행 계획안 (**의사결정 확정본 · C안 Warm Stone & Deep Forest 기준**)  
> **작성 기준**: `c:\Users\kyung\project\planner` 실제 UI 소스 코드(`ui/theme/*`, `ui/screens/*`, `ui/components/*`, `MainActivity.kt`, `goal_widget_layout.xml`, `GoalWidgetProvider.kt`, `WearApp.kt`, `ActivityTileService.kt`) 정밀 감사 및 WCAG 상대 휘도 기반 대비 실측  
> **확정 일자**: 2026-12-27 (팔레트 **C안** 사용자 확정, 나머지 6개 기술·디자인 항목 위임 확정 완료)  
> **선행 문서 관계**: 기능/IA 개편([UX_기능_개선_계획안.md](./UX_기능_개선_계획안.md))과 안정화/감사([추가_개선_계획안.md](./추가_개선_계획안.md))의 **이미 반영된 항목을 재검증한 뒤, 순수 UX·비주얼 모던화 및 잔여 품질 공백**에 집중함  
> **비구현 원칙**: 본 작업은 계획안 확정만 수행하며, 기존 소스 코드·리소스·빌드 설정·기존 문서는 일체 수정하지 않음

---

## 1. 핵심 방향 요약 (Executive Summary)

### 1.1 왜 지금 모던 UX 리프레시인가
기능적 뼈대(4탭 `오늘 / 목표 / 인사이트 / 함께` + 전용 `설정` + `QuickRecordBottomSheet` + `DailyClockView` + `MapScreen` 클러스터링 + Wear OS/위젯)는 이미 갖춰졌다. 그러나 현재 UI 코드는 **기능을 빠르게 안착시키는 데 초점**이 맞춰져 있어, 체감 완성도가 떨어지는 전형적인 구조적 한계가 존재한다.

1. **구형 다크 팔레트 & 대비 결함**: 채도가 높은 네이비(`#1A1A2E`) 기반 배경과 하드코딩 `Color(0x...)` **24건**(테마 파일 제외)이 혼재하며, 다크 모드 `primary = #C82846`이 카드(`#1E2A4A`) 위에서 **2.59:1**로 무너지는 등 WCAG AA(4.5:1) 미달 조합이 곳곳에 남아 있다.
2. **시각 위계 부재 & 컴포넌트 단조로움**: 모든 카드가 동일한 `surfaceVariant` + `16.dp` 라운드 박스이고, 모드 전환·만족도(`1..5`)·기간 필터·공유 목표가 전부 똑같은 `FilterChip`으로 표현되어 한눈에 우선순위가 들어오지 않는다.
3. **원시 이모지 과용 & 정적 타이포그래피**: UI 타이틀·배지·버튼에 유니코드 이모지 **25건**이 박혀 있어 기기/제조사별 톤이 들쭉날쭉하며, 타이머·통계 숫자에 고정폭 숫자(`tnum`)와 브랜드 한글 폰트(예: Pretendard)가 적용되지 않아 숫자가 매초 떨리고 정교함이 부족하다.
4. **모션·햅틱·공간감 부재**: 앱 전체에 `AnimatedVisibility` 2곳만 존재하며 화면 전환·카드 펼침·완료 체크·숫자 롤링·햅틱 피드백이 거의 없고, 미니 타이머 바가 `TodayScreen`에만 갇혀 있으며 `48.dp` 미만 소형 `IconButton`이 **23곳** 남아 있다.
5. **멀티 서피스 이질감**: 홈 위젯(`#1C1C2E` 단색 직각)과 Wear OS(`#1A1A2E` + `34.dp` 버튼 + 원시 텍스트 타일)가 라이트/다크/AMOLED·Material You 톤과 동떨어져 있다.

### 1.2 디자인 콘셉트: **"Calm Precision" (차분한 정밀함)**
> Linear · Things 3 · Amie · Toss 계열의 **정제된 타이포그래피 + 절제된 포인트 컬러 + 섬세한 톤 계층 + 즉각적인 마이크로 인터랙션**을 Planner의 '목표 → 계획 → 집중 → 회고' 흐름에 이식한다.

| 디자인 원칙 | AS-IS (현재) | TO-BE (목표) |
|---|---|---|
| **색상 절제 (Quiet Accent)** | 네이비 단색 카드 + 24곳 하드코딩 원색 + 다크 `primary` 2.59:1 | Warm Stone & Deep Forest 서피스 계층 + 절제된 포인트 + **전 조합 WCAG AA(5.02:1↑)** |
| **타이포 & 숫자 정밀성** | 시스템 기본 폰트, 인라인 `10~13.sp` 혼재, 숫자 흔들림 | **Pretendard 4웨이트 번들** + 15슬롯 토큰 + 타이머/지표 **`tnum`(tabular numerals)** + 명확한 Hero 숫자 대비 |
| **아이콘 & 메타 언어** | 원시 유니코드 이모지 25건(`🔥🎯📋✍️⏰📈📍⚡`) | **Rounded Vector 아이콘 + 틴트 아이콘 배지**로 UI 크롬 통일 (이모지는 소셜 리액션 UGC에만 제한) |
| **촉각적 모션 (Tactile Motion)** | `AnimatedVisibility` 2곳, 햅틱 0건, 상태 점프 | `Motion.kt` 공통 커브(Spring/FadeThrough), **완료 체크·숫자 롤링·진행 링 애니메이션 + 햅틱** |
| **레이어드 여백 (Layered Depth)** | 동등한 `surfaceVariant` 박스 적층, 필터 바 공간 잠식 | `1dp` 헤어라인 보더 + 미세한 톤 단차(L0→L1→L2) + 플로팅 글래스 미니 타이머·지도 필터 필 |
| **포용 & 일관 생태계** | 소형 `IconButton` 23곳, 위젯/워치 구형 톤 | **전 컨트롤 `48dp` 터치 영역**, `WindowSizeClass` 반응형, **홈 위젯·Wear OS·다크 지도**까지 일체형 톤 |

---

## 2. 현황 정밀 감사 (실측 근거 기반)

### 2.1 색상 대비 실측 결과 (WCAG 2.1 기준, 본문 4.5:1 / 큰 글씨 3.0:1)

| 현재 조합 (파일 위치) | 실측 대비 | 판정 | 비고 |
|---|---:|---|---|
| `AccentAccessible (#C82846)` vs Dark Card (`#1E2A4A`) (`Theme.kt:15`, `ReportSummaryCard`, `EntryCard`) | **2.59:1** | ❌ 심각 | `DarkColorScheme.primary`가 어두운 카드 위 텍스트로 쓰여 가독성 붕괴 |
| `Accent (#E94560)` vs White (`MainActivity.kt:269`, `QuickRecordBottomSheet.kt:625`, `ShareScreen.kt:530`, `OnboardingScreen.kt:250`) | **3.83:1** | ❌ 미달 | 버튼·FAB·CTA 텍스트가 AA 기준 미달 |
| `Accent (#E94560)` vs Dark Card (`#1E2A4A`) (`TodayScreen.kt:338`, `SettingsScreen.kt:357`) | **3.69:1** | ❌ 미달 | 다크 모드 섹션 제목·달성률 텍스트 |
| `Accent (#E94560)` vs Light Card (`#F0F2F8`) | **3.42:1** | ❌ 미달 | 라이트 모드 배지·강조 텍스트 |
| `Color(0xFFFFB74D)` vs Light Card (`#F0F2F8`) (`GoalsScreen.kt:257`, `InsightsScreen.kt:578`, `SettingsScreen.kt:371`, `QuickRecordBottomSheet.kt:481`, `EntryEditDialog.kt:338`) | **1.55:1** | ❌ 심각 | 라이트 모드에서 거의 보이지 않음 |
| `Color(0xFFFF9800)` vs White / Light Card (`TodayScreen.kt:301,356`, `GoalsScreen.kt:330`) | **2.16 / 1.93:1** | ❌ 심각 | 일시정지 버튼 흰 아이콘, 이월 배너, 지연 배지 |
| `Color(0xFFCE93D8)` vs Light Card (`#F0F2F8`) (`EntryCard.kt:134`) | **2.13:1** | ❌ 심각 | "전날 이어짐" 스필오버 배지 |
| `Color(0xFF4CAF50)` vs White / Light Card (`TodayScreen.kt:294`, `GoalsScreen.kt:253,328,347`, `EntryCard.kt:200`, `MapScreen.kt:601`, `ShareScreen.kt:411`, `SettingsScreen.kt:371`, `LocationRow.kt:63`) | **2.78 / 2.48:1** | ❌ 미달 | 재개 버튼, 위치명·달성 완료·허용됨 텍스트 |
| `Color(0xFF2196F3)` vs White / Light Card (`GoalsScreen.kt:329`) | **3.12 / 2.79:1** | ❌ 미달 | "순조" 페이스 배지 |

> ※ `Color.kt`에 이미 `SuccessDark/Light`, `WarningDark/Light`, `SpilloverDark/Light`가 정의되어 있으나 `TodayScreen.kt` 일부를 제외한 나머지 화면은 여전히 하드코딩 `Color(0x...)`를 직접 참조하고 있다.

### 2.2 인터랙션·접근성·구조 감사 요약

| 영역 | 실측 현황 (코드 근거) | UX 영향 |
|---|---|---|
| **하드코딩 색상** | `ui/theme/` 외 **24곳** (`CategoryManageDialog`, `EntryCard`, `EntryEditDialog`, `QuickRecordBottomSheet`, `GoalsScreen`, `InsightsScreen`, `LocationRow`, `MapScreen`, `SettingsScreen`, `ShareScreen`, `TodayScreen`) | 라이트/다크 전환 시 색 깨짐, 테마 일괄 교체 불가 |
| **소형 터치 영역 (`<48dp`)** | `IconButton` **23곳**: `CategoryManageDialog`(7곳: `28~36dp`), `GoalsScreen`(4곳: `28~30dp`), `MapScreen`(4곳: `28~30dp`), `TodayScreen`(2곳: `32~36dp`), `EntryCard`(2곳: `28dp`), `LocationRow`(2곳: `28dp`), `ShareScreen`(1곳: `36dp`), `TemplateDialog`(1곳: `40dp`) | 한 손 조작 시 오탭 빈발, Material/Play 접근성 경고 |
| **모션 / 햅틱** | `AnimatedVisibility` 단 **2곳**(`QuickRecordBottomSheet.kt:525`, `ShareScreen.kt:557,568`), `Crossfade`/`AnimatedContent`/`LocalHapticFeedback` **0건** | 정적이고 투박한 화면 전환, 조작 완료 감각 부족 |
| **반응형 / 인셋** | `WindowSizeClass` **0건**, `imePadding()` **0건**(`QuickRecordBottomSheet`), `OnboardingScreen` `verticalScroll` 누락 | 키보드/작은 화면/폴더블/태블릿 대응 취약 |
| **이모지 혼용** | UI 크롬·타이틀·버튼 내 원시 이모지 **25건** | OS·제조사별 렌더링 편차, 전문적 브랜드 인상 저하 |
| **주 시작 요일 불일치** | `MonthCalendar`(`StatsCalendars.kt:46`, **일~토**) vs `HeatmapCalendar`(`StatsCalendars.kt:150`, **월~일**) | 같은 월간 탭 안에서 요일 열이 어긋나 인지 혼란 |
| **7개 대형 UI 파일** | `MapScreen`(730줄), `TodayScreen`(672줄), `QuickRecordBottomSheet`(670줄), `ShareScreen`(656줄), `InsightsScreen`(601줄), `GoalsScreen`(595줄), `EntryEditDialog`(546줄) | 디자인 시스템 일괄 이식·프리뷰 작성·유지보수 어려움 |
| **위젯 / 워치** | `goal_widget_layout.xml`(다크 `#1C1C2E` 고정, `previewLayout`/`targetCellWidth`/`Chronometer` 없음), `WearApp.kt`(`34dp` 버튼, `Wear MaterialTheme` 없음), `ActivityTileService.kt`(원시 `Column`+`Text` 2줄) | 홈 화면·손목에서의 브랜드 일관성 단절 |

---

## 3. 목표 디자인 시스템 아키텍처 (Design System v2)

### 3.1 컬러 팔레트 확정 (**C안: Warm Stone & Deep Forest**)

| 팔레트 안 | 상태 | 무드 / 레퍼런스 | Dark Bg / Card / Primary | Light Bg / Card / Primary | 검증 대비 (강조/카드) |
|---|---|---|---|---|---|
| **C안: Warm Stone & Deep Forest** | **✅ 확정** | Things 3 · 웰니스 계열 · 따뜻하고 눈이 편안한 일상 루틴 | `#101311` / `#141715` / **`#52B788`** (onPrimary `#071A11`) | `#F7F6F2` / `#FFFFFF` / **`#1F6F50`** (onPrimary `#FFFFFF`) | Dark **7.30:1** · Light **6.09:1** |
| A안: Obsidian & Coral-Rose | 미채택 | 기존 브랜드 계승 · 선명한 집중감 | `#0E1117` / `#161B24` / `#FF6B81` | `#F7F8FA` / `#FFFFFF` / `#D12F4B` | Dark 6.31:1 · Light 4.98:1 |
| B안: Calm Slate & Electric Indigo | 미채택 | Linear · Notion 계열 · 차분한 생산성 | `#0D1017` / `#141720` / `#818CF8` | `#F6F7FB` / `#FFFFFF` / `#4F46E5` | Dark 6.00:1 · Light 6.29:1 |

#### C안 확정 상세 토큰 명세 (`ui/theme/Color.kt` → `PlannerColors` `CompositionLocal`)

| 시맨틱 토큰 | Dark 모드 | Light 모드 | 실측 대비 (카드 표면 기준) | 용도 |
|---|---|---|---|---|
| `canvas` (`background`) | `#101311` | `#F7F6F2` | 본문 Dark **16.90:1** / Light **15.52:1** | 최하단 화면 배경 (L0) |
| `surface` (바/시트) | `#121513` | `#FFFFFF` | 본문 Dark **16.62:1** / Light **16.79:1** | 상단 헤더, 하단 내비, 시트 베이스 |
| `card` (`surfaceContainerHigh`) | `#141715` | `#FFFFFF` | 본문 Dark **16.32:1** / Light **16.79:1** | 기본 카드 (L1) + `1dp` `hairline` 보더 |
| `cardElevated` (`surfaceContainerHighest`) | `#1E2420` | `#ECF2EE` | 본문 Dark **14.29:1** / Light **14.79:1** | 중첩 요소, 칩, 트랙, 호버/선택 상태 (L2) |
| `hairline` (`outlineVariant`) | `#28302A` | `#E2E0D8` | 장식선 | 카드 `1dp` 보더, 섹션 헤어라인 |
| `textPrimary` (`onSurface`) | `#F2F4F1` | `#1C1E1B` | Dark **16.32:1** / Light **16.79:1** | 본문, 제목, Hero 숫자 |
| `textSecondary` (`onSurfaceVariant`) | `#9AA59C` | `#5A625B` | Dark **7.08:1** / Light **6.30:1** (L2: 6.20 / 5.55) | 보조 설명, 타임스탬프, 캡션 |
| `primary` | `#52B788` | `#1F6F50` | Dark **7.30:1** / Light **6.09:1** (L2: 6.39 / 5.37) | 진행 링, 활성 탭, 강조 텍스트, CTA |
| `onPrimary` | `#071A11` | `#FFFFFF` | Dark **7.29:1** / Light **6.09:1** | `primary` Filled 버튼/FAB 전경 |
| `primaryContainer` / `onPrimaryContainer` | `#163024` / `#B7E4CC` | `#DDEEE5` / `#0E3A28` | Dark **10.11:1** / Light **10.54:1** | 선택 탭 캡슐, 활성 필터, 틴트 강조 박스 |
| `success` | `#6EE7B7` | `#15803D` | Dark **11.84:1** / Light **5.02:1** | 목표 달성, 완료 체크, 위치 허용됨 |
| `warning` | `#FBBF24` | `#B45309` | Dark **10.82:1** / Light **5.02:1** | 페이스 지연, 일시정지, 이월 배너 |
| `info` | `#60A5FA` | `#1D4ED8` | Dark **7.10:1** / Light **6.70:1** | 순조 페이스, 일반 안내, 동기화 |
| `spillover` | `#C4B5FD` | `#6D28D9` | Dark **9.78:1** / Light **7.10:1** | 자정 넘김(`전날 이어짐`) 배지 |
| `danger` (`error`) / `onDanger` | `#F87171` / `#2B0A0A` | `#B91C1C` / `#FFFFFF` | Dark **6.53:1** (버튼 6.60) / Light **6.47:1** | 삭제, 유효성 오류 |

> **Primary vs Success 구분 규칙**: C안은 브랜드 강조(`#52B788`/`#1F6F50`)와 달성(`#6EE7B7`/`#15803D`)이 같은 녹색 계열이므로, **색상 단독 구분을 금지**하고 반드시 형태/아이콘으로 구분한다(`Primary` = 진행 링·활성 탭·`▶` 시작 CTA / `Success` = `CheckCircle` 채움 아이콘·`"달성 완료"` 라벨·민트 톤).  
> **Android 12+ Dynamic Color (확정)**: `설정 > 화면 테마`에 `시스템 색상에 맞추기 (Material You)` 토글을 제공하되 **기본값 `OFF`**(Warm Stone & Deep Forest 브랜드 톤 기본 유지).  
> **하드코딩 `Color(0x...)` 전면 제거 규칙**: `ui/theme/` 바깥 파일에서는 `Color(0x...)` 리터럴과 `Color.White`/`Color.Black` 직접 사용을 금지하고(사진 위 오버레이 스크림만 `PlannerColors.scrim` 허용), 모두 `MaterialTheme.colorScheme.*` 또는 `PlannerTheme.colors.*`를 참조한다.

### 3.2 타이포그래피 & 숫자 정밀도 (`ui/theme/Type.kt`)
- **서체 (확정)**: **Pretendard 정적 서브셋 4웨이트(`Regular / Medium / SemiBold / Bold`, SIL OFL)**를 `res/font/`에 번들(약 +2~3MB). 한글·영문 조화와 숫자 폭(`tnum`) 품질을 확보한다.
- **고정폭 숫자(`tnum`) 표준화**: `val TabularStyle = TextStyle(fontFeatureSettings = "tnum")` 확장 프로퍼티를 두고, **타이머 시계, 달성률 `%`, 오늘 집중 시간, 통계 요약, 캘린더 날짜, 페이스 수치**에 전면 적용해 매초 숫자가 흔들리거나 정렬이 어긋나는 현상을 제거한다.
- **인라인 `sp` 제거**: `fontSize = 10.sp / 11.sp / 12.sp / 13.sp` 하드코딩을 `PlannerTypography` 15슬롯 + `labelMicro` (최소 `11.sp` 권장, 가독성 보장) 체계로 통합한다.

### 3.3 형태(Shape)·간격(Spacing)·고도(Elevation) 토큰 (`ui/theme/Shape.kt`, `ui/theme/Dimens.kt`)
- **Shape**: `Chip / Badge = 8.dp (또는 Full Pill)`, `Inner Item = 12.dp`, `Card = 20.dp` (현대적이고 부드러운 실루엣), `BottomSheet / Dialog = 28.dp`, `Squircle FAB = 18.dp`, `MiniTimer Capsule = 24.dp`.
- **Spacing (4dp 그리드)**: 화면 좌우 패딩 `20.dp` (기존 `16.dp`보다 한결 여유로운 여백), 카드 내부 패딩 `16~20.dp`, 카드 간격 `12.dp`, 섹션 상하 간격 `24.dp`.
- **Elevation 전략**: 무거운 그림자 대신 **배경 명도 단차 + `1.dp` `hairline` 보더** 중심의 플랫-모던 레이어링(다크 모드에서 그림자 대신 보더가 훨씬 정교해 보임). 플로팅 미니 타이머·지도 필터 필·FAB에만 미세 `shadowElevation = 6~10.dp` 부여.

### 3.4 모션 & 햅틱 시스템 (`ui/theme/Motion.kt`)
| 토큰 / 인터랙션 | 사양 | 체감 효과 |
|---|---|---|
| **탭 전환 (`NavHost`)** | `fadeIn(200ms)` + 미세 `slideInVertically(4% → 0%)` / `fadeOut(150ms)` | 딱딱한 화면 컷 제거, 가벼운 공기감 |
| **`settings` 진입 / 복귀** | 수평 슬라이드(`240ms`, FastOutSlowIn) | 계층적 드릴다운 명확화 |
| **진행 바 / Hero 링** | `animateFloatAsState(spring(dampingRatio = 0.8f, stiffness = 220f))` | 수치 변화 시 부드럽고 탄력 있는 차오름 |
| **숫자 카운터 / 타이머 상태** | `AnimatedContent` 숫자 수직 슬라이드 + 측정 중 `breathing dot` (`infiniteRepeatable` 1.2s 알파 펄스) | 살아있는 집중 세션 인지 |
| **카드 펼침 / 계획 완료** | `animateContentSize(spring)` + 체크 아이콘 스케일 팝(`0.85 → 1.08 → 1.0`) + `TextDecoration` 페이드 | 완료 시 성취감 극대화 |
| **햅틱 피드백 (`LocalHapticFeedback`)** | 계획 완료·카운트 `+1`·이모지 반응(`TextHandleMove` 또는 `VIRTUAL_KEY`), 타이머 정지/목표 달성(`LongPress` / `CONFIRM`) | 물리적 손맛과 즉각 확인감 |
| **모션 접근성** | 시스템 "애니메이션 제거"(`animator_duration_scale == 0`) 존중 | 멀미·민감 사용자 배려 |

### 3.5 아이콘·이모지 정책 & 공통 UI 프리미티브 (`ui/components/design/`)
- **아이콘 통일**: UI 타이틀/라벨/버튼의 원시 이모지 25건을 `Icons.Rounded.*`(일관된 둥근 모서리 스타일) + `32~36dp` 파스텔 틴트 원형/라운드 아이콘 배지(`IconBadge`)로 교체.
  - 예외: 소셜 피드 **이모지 반응(`👍 🔥 👏 💪`)**과 사용자가 직접 입력한 메모/목표 제목 내 이모지는 그대로 유지.
- **신규 공통 컴포넌트 8종**:
  1. `PlannerCard`: `20.dp` 라운드 + `card` 표면 + `1.dp hairline` 보더 + 선택 시 `1.5.dp primary/category` 보더 표준 래퍼.
  2. `SegmentedPillBar`: `FilterChip` 남용 대체용 슬라이딩 인디케이터(`animateDpAsState`) 탭/모드 스위처 (`일간/주간/월간/장소`, `시간/횟수`, `RecordMode`).
  3. `StatusBadge`: 도트/아이콘 + 짧은 라벨 + 시맨틱 틴트 배경 (`순조`, `지연`, `달성`, `전날 이어짐`, `허용됨`).
  4. `HeroProgressRing`: `Canvas` 기반 라운드 캡 원형 아크 진행률 게이지(다중 세그먼트 또는 단일 + 페이스 눈금 지원).
  5. `SectionHeader`: 좌측 타이틀+카운트 배지, 우측 보조 액션(`+ 추가`, `전체 보기`) 높이·정렬 통일.
  6. `EmptyStateView`: `48dp` 틴트 아이콘 서클 + 핵심 1줄 + 보조 1줄 + 즉시 실행 버튼(CTA).
  7. `IconBadge`: 설정/목록 좌측용 `36.dp` 라운드(`10.dp`) 14% 틴트 컨테이너 + 단색 아이콘.
  8. `GlobalMiniTimerBar`: `MainActivity` `Scaffold` 레벨 플로팅 캡슐 타이머 바(전 탭 공통 노출).

---

## 4. 화면별 모던 UX 업데이트 명세 (Before → After)

### 4.1 앱 셸 & 내비게이션 (`MainActivity.kt`)
- **전역 플로팅 미니 타이머 바 (`GlobalMiniTimerBar`)**:
  - 기존: `TodayScreen.kt:263` 내부에만 있어 다른 탭에서 타이머 제어 불가.
  - 개선: `Scaffold`의 `bottomBar` 바로 위에 플로팅 캡슐(`24.dp` 라운드, 미세 그림자, 좌측 컬러 펄스 점 + 카테고리명 + `tnum` 경과 시간 + 우측 `48dp` 원형 `일시정지/재개` 및 `정지` 버튼)을 전역 배치. 탭하면 확장 타이머/노트 확인 시트(또는 `오늘` 탭 포커스) 오픈.
  - 최적화: `elapsedSeconds` 구독을 `GlobalMiniTimerBar` 내부로 격리해 1초 틱마다 `MainActivity` 루트가 리컴포지션되지 않도록 개선.
- **슬림 모던 하단 내비게이션 바**:
  - `Icons.Filled` (선택) ↔ `Icons.Outlined` (비선택) 전환 + 상단 `1.dp hairline` 보더 + 선택 캡슐 인디케이터 톤 정제(`primaryContainer`) + 중복 `contentDescription` 제거.
  - `showFab`: `RoundedCornerShape(18.dp)` 모던 Squircle FAB + `primary`/`onPrimary` 토큰 사용 (`TodayScreen` 내 중복 `+ 기록` 텍스트 버튼 제거로 헤더 정돈).
- **스플래시 / 초기 로딩**: 단순 `CircularProgressIndicator` 대신 브랜드 심볼 페이드 인.

### 4.2 오늘 (`TodayScreen.kt` → `today/` 모듈 분할)
```
┌──────────────────────────────────────────────┐
│  12월 27일 토요일           [🔥 5일]  [⚙]     │ ← 날짜 메인, 요일/스트릭 정제 Pill
├──────────────────────────────────────────────┤
│  ┌────────────────────────────────────────┐  │
│  │   ╭───╮    02:45:10        오늘 목표    │  │ ← Hero Bento 카드:
│  │   │73%│    오늘 집중 시간   3 / 4 달성   │  │   라운드 아크 링 + tnum Hero 숫자
│  │   ╰───╯    어제보다 +25분   다음: 학습  │  │   (탭 시 목표 탭 이동)
│  └────────────────────────────────────────┘  │
│                                              │
│  ┌ ⚠ 어제 미완료 계획 2개         [모두 ▾] ┐  │ ← 접이식 Warning Tonal 배너
│  └────────────────────────────────────────┘  │   (하드코딩 0xFFFF9800 제거)
│                                              │
│  오늘의 계획  2/4                  [+ 추가]   │
│  ┌────────────────────────────────────────┐  │
│  │ ○  백엔드 학습 60분             [ ▶ ]  │  │ ← 좌측 48dp 체크 + 카테고리 도트
│  │    기술 · 오후 8:00 예정        (48dp) │  │   + 타임블록 시각 + 우측 원탭 ▶
│  ├────────────────────────────────────────┤  │   (스와이프로 삭제/건너뛰기)
│  │ ●  아침 러닝 30분  (취소선·페이드) 32분 │  │ ← 완료 시 애니메이션 축소/완료칩
│  └────────────────────────────────────────┘  │
│                                              │
│  원탭 루틴                                   │
│  [● 공원 러닝 30분 · 위치]  [● 독서 · 타이머] │ ← 칩 높이·메타 아이콘 통일
│                                              │
│  오늘의 타임라인  4건                        │
│  ┌────────────────────────────────────────┐  │
│  │ ▌ 기술   09:00–10:30            1시간30│  │ ← 좌측 3dp 컬러 바 + tnum 값
│  │   알고리즘 문제 풀이 · 도서관          │  │   탭 시 spring 아코디언 펼침
│  └────────────────────────────────────────┘  │   (수정/삭제/사진/목표칩)
├──────────────────────────────────────────────┤
│  ┌─ ◉ 기술 · 측정 중   00:24:18  [⏸] [⏹] ─┐  │ ← 전역 플로팅 미니 타이머
│  └────────────────────────────────────────┘  │
│   [오늘]     [목표]     [인사이트]     [함께]  │
└──────────────────────────────────────────────┘
```
- **핵심 UX 개선**:
  - `AddPlanItemDialog`를 모던 **바텀시트**(`AddPlanItemSheet`)로 업그레이드하며, 기존 계획 **수정 모드**, **타임블록 시작/종료 시각**, **횟수(`plannedCount`)** 입력까지 지원해 `DailyClockView`의 계획 블록과 완벽히 연결.
  - `오늘의 계획` 항목 우측 `Close` 아이콘을 제거(또는 `MoreVert`/스와이프 액션으로 통합)하여 행당 시각 요소를 `체크 + 제목/메타 + 실행 CTA` 3개로 압축.
  - `원탭 루틴` 카드는 **단순 탭(즉시 저장/타이머) + 롱프레스(항상 타이머/편집)** 이중 힌트를 깔끔하게 제공.
  - `EntryCard` 펼침/접힘에 `animateContentSize(spring)` 적용, `Count` 증감 버튼 터치 영역을 `28dp` → `40~48dp` 히트 슬롭 확보, 사진 썸네일은 `10.dp` 라운드 + 탭 시 전체 화면 프리뷰 지원.

### 4.3 목표 (`GoalsScreen.kt` → `goals/` 모듈 분할)
- **상단 헤더 & 필터**: `◀ 2026년 12월 ▶` 중앙 정렬 + 우측 `보관함` 아이콘(`Archive` 시트에서 보관된 목표 조회·복원) + `SegmentedPillBar`(`전체/일간/주간/월간/기한`).
- **요약 Hero 카드**: 단순 숫자 3개(`진행/달성/지연`) 대신 **전체 달성률 게이지 + 상태 3분할 미니 칩(클릭 시 해당 상태만 필터링!)**.
- **목표 카드 정제**:
  - 우측에 `28dp` 아이콘 3개(`Edit`/`Archive`/`Delete`)가 밀집한 문제 → **단일 `48dp` `MoreVert` 메뉴**(수정 / 다음 달로 복제 / 그룹 공유 / 보관 / 삭제).
  - 진행률 바에 **기대 페이스 눈금(Pace Marker Tick)** 오버레이: 오늘 시점까지 도달했어야 하는 위치를 세로 `2dp` 선으로 표시해 텍스트를 읽지 않아도 "앞서감/뒤처짐"을 즉시 직관 인지!
  - `BOTH`(시간+횟수) 목표는 2단 라벨 정렬 + `tnum` 퍼센트 우측 정렬 + 완료 상태 체크 시 스프링 축하 피드백.
  - 하단 액션 행은 `TextButton` 나열 대신 **간결한 Primary Tonal CTA (`▶ 시작` 또는 `+1회`) + `오늘 계획에 담기` 보조 칩** 2개로 간결화.
- **목표 생성/수정 폼**: `AlertDialog` → **`ModalBottomSheet`** (키보드 `imePadding()` + 프리셋 시간 `15/30/60/120분` 빠른 선택 칩).

### 4.4 인사이트 (`InsightsScreen.kt`, `DailyClockView.kt`, `StatsCalendars.kt`, `StatsCharts.kt`)
- **서브 내비게이션**: 기본 Material `TabRow` → **플로팅 `SegmentedPillBar`** (`일간 | 주간 | 월간 | 장소`).
- **일간 뷰**:
  - **계획 대비 실행 Hero 카드**: 링/바 2중 지표 + `실제 vs 계획` 간결한 숫자 대비(`tnum`).
  - **`DailyClockView` 24시간 타임라인 리파인**:
    - **현재 시각 라이브 라인(`Now Indicator`)**: `primary` 원형 도트 + 얇은 가로선.
    - **스마트 시간대 포커스**: 기본 06:00~24:00(또는 기록이 있는 구간으로 자동 스크롤) + 상단 `전체 24h` 토글로 스크롤 부담 절반 축소.
    - 시각 미지정 기록(`startTime == 0`)이나 횟수 기록은 타임라인 하단 **"시간 미지정 · 횟수 요약"** 필 바에 모아 누락 없이 노출.
    - 실제 블록 `10.sp` 미세 텍스트 → `11.sp` + 라운드 `8.dp` + 좌측 미세 보더로 선명화.
  - **`HourlyBarChart` 고도화**: 얇은 단색 막대 → 상단 라운드(`4.dp`) + **최고 집중 시간대 하이라이트 + 평균 점선 + 탭 시 시간대 요약 툴팁(`"14시 · 52분"`)** + **`showCountMode` 지원**.
  - 검색바: 모던 **라운드 필 서치바(`24.dp`)** + 필터 결과 없을 때 `EmptyStateView`.
- **주간 / 월간 뷰**:
  - **`MetricModeToggle`**: `FilterChip` 2개 → **`SegmentedPillBar` (`시간` / `횟수`)**.
  - **`MonthCalendar` & `HeatmapCalendar` 주 시작 통일**: 두 캘린더 모두 **월~일**로 통일(기존 일~토 vs 월~일 혼재 해소). `aspectRatio(1f)` 대신 `heightIn(min = 42.dp)`로 시스템 글꼴 `1.5x` 확대 시 잘림 방지. 오늘 날짜 링 표시 + 선택 날짜 반전 하이라이트 + 히트맵 5단계 정교한 톤 그라데이션(`cardElevated` → `primary` 단계).
  - **`MonthlyCumulativeLineChart` 고도화**: 꺾은선(`lineTo`) → **부드러운 Cubic Bezier 곡선 + 하단 수직 그라데이션 에리어 채우기 + 목표 페이스 점선 + 드래그/탭 스크러빙 툴팁 + `showCountMode` 지원**.
  - **`ReflectionCard` 저널화**: 저장된 회고가 있을 때 기본은 **아늑한 저널 요약 카드**(만족도 도트 + 잘한 점/실천 한 줄 + `[편집]`), 작성/편집 시에만 입력 폼 확장. 만족도 `1..5`는 **`FilterChip` 대신 5단계 인터랙티브 세그먼트/표정 아이콘 바**, 미달 목표 `-15%` 조정 카드에 시맨틱 `warning` 토큰 적용 및 저장 완료 스낵바/햅틱 피드백.

### 4.5 장소 / 지도 (`MapScreen.kt` → `map/` 모듈 분할)
- **다크 모드 지도 눈부심 제거**: 다크 테마일 때 `osmdroid` `TilesOverlay`에 저채도 야간 `ColorMatrixColorFilter`를 적용해 앱 전체의 Warm Stone 다크 톤(`#101311`)과 완벽하게 어우러지도록 개선(라이트 모드에서는 원본 밝은 타일 유지 + `지도 밝기` 토글 옵션).
- **풀블리드 지도 + 플로팅 컨트롤**:
  - 상단 2줄 필터 바(화면 상단 ~100dp 잠식) → **지도 위 플로팅 반투명 필(Floating Glass Pill)**로 기간(`전체/주간/월간`) 및 카테고리 드롭다운/칩을 슬림하게 배치.
  - 하단 고정 44% 목록 → **드래그 가능한 2~3단 스냅 시트(Peek / Half / Full)**로 지도와 목록을 자연스럽게 탐색.
- **세련된 마커 & 클러스터**:
  - 선택 핀의 원색 노란 테두리(`Color.YELLOW`, `MapScreen.kt:674`) → **이중 화이트/브랜드 헤일로 링 + 미세 드롭 섀도**.
  - 클러스터 배지: 텍스트 폭 자동 계산 + 세련된 필 캡슐(`건수 · 총 시간`).
- **장소 인사이트 카드 추가**: 선택된 장소(또는 클러스터 시트 상단)에 **총 투자 시간 · 방문 횟수 · 주 활동 카테고리** 3지표 요약 스트립 추가.
- **태블릿/가로 화면**: `WindowSizeClass.Expanded` 이상에서 **좌측 지도(60%) / 우측 장소 인사이트 리스트(40%)** 2단 분할 레이아웃 적용.

### 4.6 함께 / 소셜 (`ShareScreen.kt` → `social/` 모듈 분할)
- **로그인 / 그룹 가입 화면 (`ShareAuthCard`, `ShareGroupCard`)**:
  - 중앙에 뜬 단순 카드 → 상단 **브랜드 Vector 심볼 + 간결한 가치 제안 문구 + 부드러운 배경 그라데이션 오브**로 첫인상 업그레이드.
  - 폼: 인라인 이메일/비밀번호 검증 헬퍼, 비밀번호 확인(회원가입), 비밀번호 재설정 링크, `Button` `onPrimary`/`primary` 대비 수정.
- **그룹 헤더 (`GroupHeader`)**: `surfaceVariant` 평면 박스 → 깔끔한 `canvas` 헤더 + 그룹명·초대코드 **원탭 복사 Pill 버튼(탭 시 아이콘이 `Copy → Check`로 1.5초 애니메이션 전환)** + 우측 `동기화`/`더보기(탈퇴·로그아웃)` 메뉴.
- **함께 도전하는 목표 보드**: `FilterChip` 가로 나열(`take(4)` 절단) → 우측 **`+ 내 목표 공유` 버튼(전체 활성 목표 바텀시트 선택)**으로 정리하고, 각 멤버 카드는 **미니 아바타 + 진행률 바 + 달성률 `tnum`**.
- **피드 카드 (`FeedItemCard`)**:
  - 작성자 아바타, 카테고리 컬러 필, 목표 진행 스냅샷(도트+`tnum`), 사진 `16:10` 라운드(`16.dp`) + **로딩 시 Shimmer 플레이스홀더 + 탭 시 전체 화면 이미지 뷰어**.
  - 이모지 반응 바: `FilterChip` → **슬림 `Full Pill` 반응 버튼(선택 시 스프링 바운스 + `primaryContainer` 테두리 + 햅틱)**.

### 4.7 설정 (`SettingsScreen.kt`) & 온보딩 (`OnboardingScreen.kt`)
- **설정 (`SettingsScreen`)**:
  - 모든 섹션을 **`IconBadge`(36dp 라운드 틴트 아이콘) + 타이틀/보조문구 + 우측 Chevron/Switch/Status Pill**의 정제된 그룹 리스트로 재편(Toss / iOS / Material3 Expressive 감성).
  - **화면 테마 프리뷰**: `FilterChip` 3개 → **3개의 미니 UI 카드(시스템 / 라이트 / 다크 썸네일)**로 직접 보고 선택 + Android 12+ Dynamic Color 토글.
  - 권한 상태: 녹색/주황 텍스트 대신 **`StatusBadge`(`허용됨` / `필요`)** + 탭 시 맥락 다이얼로그.
  - `Wear OS 동기화` 행에 연결 상태 도트, `정보` 섹션에 버전·온보딩 다시보기·개인정보 안내.
- **온보딩 (`OnboardingScreen`)**:
  - `verticalScroll` 추가(작은 화면 잘림 방지) + **`HorizontalPager` 스와이프 + Animated Capsule Indicator**.
  - Step 0: 큰 `🎯` 이모지(`56.sp`) 대신 **커스텀 미니 카드 콜라주(Hero 링 + 체크 계획 + 미니 차트 모형)**가 살짝 떠오르는 모션.
  - Step 1: 목표 프리셋 카드를 **체크 애니메이션 + 카테고리 컬러 보더 + 아이콘 배지**로 매력화.
  - Step 2: 저녁 리마인더 시각 `18/20/21/22` 칩에 더해 **`직접 선택(TimePicker)`** 지원(설정 화면과 일관성 확보).

### 4.8 빠른 기록 바텀시트 (`QuickRecordBottomSheet.kt` → `record/` 분할) & 다이얼로그
- `imePadding()` + `navigationBarsPadding()` 적용으로 키보드/제스처 내비 겹침 완전 제거.
- `RecordMode` 가로 스크롤 `FilterChip` 5개 → **전체 폭 `SegmentedPillBar` (`타이머 | 시간 | 기간 | 횟수 | 이벤트`)**.
- **타이머 모드**: 큰 목표 시간 프리셋 카드(`15 / 25 / 45 / 60분` + `자유 스톱워치`)로 시각적 몰입감 강화.
- **횟수 모드**: 큰 `tnum` 카운터 숫자 + `AnimatedContent` 슬라이드 + `48dp` 원형 `-` / `+` 버튼 + 햅틱.
- **세부 정보(`메모·사진·위치`)**: 접힘 요약 칩(예: `"위치 포함 · 사진 1장"`)을 헤더에 표시해 펼치지 않아도 첨부 상태 즉시 확인.
- **`CategoryManageDialog` / `TemplateDialog` / `CalendarSettingsDialog`**: `AlertDialog` 과밀 폼 → **일관된 모달 바텀시트 또는 표준화 라운드 `28.dp` 다이얼로그**, 색상 스와치 선택 링 `48dp` 터치 영역, 템플릿 편집 및 위치 선택기 연계 개선.
- **앱 아이콘 (`ic_launcher_*.xml`, 확정 교체)**: 단순 흰 원+체크 → Deep Forest(`#1F6F50` / `#52B788`) & Warm Stone(`#F7F6F2`) 기반의 기하학 진행 링 + 체크 마크 심볼 + Android 13+ **`monochrome` 테마 아이콘 레이어** 추가.

---

## 5. 멀티 서피스(홈 위젯 · Wear OS) 시각 일체화

| 서피스 | 현재 상태 | 모던 업데이트 방향 |
|---|---|---|
| **홈 위젯** (`goal_widget_layout.xml`, `goal_widget_info.xml`, `GoalWidgetProvider.kt`) | `#1C1C2E` 단색 직각 배경, 원시 이모지 버튼(`▶ 타이머`), 라이트/동적 테마 없음, `targetCellWidth`/`previewLayout`/`description` 누락 | `20dp` 라운드 배경(`drawable/widget_bg.xml`) + **`values-night` 라이트/다크 자동 대응**(및 API 31+ `@android:color/system_*` 동적 색상 검토), 정적 타이머 텍스트 대신 **`Chronometer` 실시간 시계**, 목표 원형/라운드 진행 바, 깔끔한 벡터 아이콘 액션 버튼, `targetCellWidth="4" / targetCellHeight="2"` + `previewLayout` 추가 *(중장기: Jetpack Glance 전환)* |
| **Wear OS 앱** (`WearApp.kt`) | `#1A1A2E` 네이비 배경, `34dp` 소형 버튼 8곳, `Wear MaterialTheme` 없음 | AMOLED 최적화 **진한 `#000000` 배경** + `#141715` 칩 + 브랜드 `#52B788` 링, 모든 원형 조작 버튼 **`48dp` 이상** 확대, `tnum` 타이머 숫자, 완료/취소/카운트 햅틱, `Wear MaterialTheme` 래퍼 적용 |
| **Wear 타일** (`ActivityTileService.kt`) | 스타일 없는 `Column` + `Text` 2줄 | `PrimaryLayout` 기반 **원형 Edge Progress Arc + 중앙 Hero 시간(`tnum`) + 목표 `%` / 스트릭 + 탭 시 앱 실행 `LaunchAction`** + `PREVIEW` 리소스 등록 |

---

## 6. 단계별 실행 로드맵 & 파일 분할 계획

```mermaid
flowchart LR
    P1["Phase 1: 디자인 파운데이션\n(1주 · Design System v2)"] --> P2["Phase 2: 핵심 여정 & 모션\n(1.5주 · 셸/오늘/목표/시트)"]
    P2 --> P3["Phase 3: 데이터 시각화 & 생태계\n(1.5주 · 인사이트/지도/공유/설정)"]
    P3 --> P4["Phase 4: 멀티 서피스 & 폴리시\n(1주 · 위젯/Wear/태블릿/QA)"]
```

### Phase 1: 디자인 파운데이션 & 토큰 정립 (예상 1주)
- **산출물**: `ui/theme/Color.kt`(확정 **C안 Warm Stone & Deep Forest** + `PlannerColors`), `Type.kt`(Pretendard 4웨이트 + `tnum`), `Shape.kt`, `Dimens.kt`, `Motion.kt`, `Theme.kt`(Dynamic Color 기본 OFF + 토글 옵션 + 대비 검증).
- **공통 프리미티브**: `ui/components/design/`(`PlannerCard`, `SegmentedPillBar`, `StatusBadge`, `HeroProgressRing`, `SectionHeader`, `EmptyStateView`, `IconBadge`, `GlobalMiniTimerBar`).
- **하드코딩 제거**: 24곳 `Color(0x...)` 전면 제거 + `Icons.Rounded.*` 매핑(이모지 25건 대체).
- **앱 아이콘 / 인셋**: `ic_launcher_*` + `monochrome` 레이어, `QuickRecordBottomSheet` `imePadding()`.
- **완료 기준(Exit Criteria)**: 라이트/다크 모든 시맨틱 컬러 WCAG AA(4.5:1+) 통과, `ui/theme/` 외 하드코딩 `Color(0x...)` 0건.

### Phase 2: 핵심 여정(오늘 · 목표 · 빠른 기록 · 셸) 리디자인 + 모션 (예상 1.5주)
- **파일 분할 병행**:
  - `TodayScreen.kt`(672줄) → `ui/screens/today/` (`TodayHeroCard`, `TodayPlanSection`, `TodayRoutineStrip`, `AddPlanItemSheet`).
  - `GoalsScreen.kt`(595줄) → `ui/screens/goals/` (`GoalsSummaryCard`, `GoalItemCard` + Pace Tick + `MoreVert`, `GoalFormSheet`, `ArchivedGoalsSheet`).
  - `QuickRecordBottomSheet.kt`(670줄) → `ui/components/record/` (`RecordModeInputs`, `RecordDetailsSection`, `ShortTimerStopDialog`).
  - `EntryEditDialog.kt`(546줄) 리파인 및 `48dp` 터치 타깃 복구.
- **전역 UX**: `MainActivity` `GlobalMiniTimerBar` 승격 + `elapsedSeconds` 리컴포지션 격리 + `NavHost` FadeThrough/Slide 전환 + Squircle FAB + `NavigationBar` Filled/Outlined 아이콘 전환 + 햅틱 피드백 연결.
- **완료 기준(Exit Criteria)**: 어느 탭에서든 타이머 제어 가능, 체크/타이머/달성 애니메이션·햅틱 정상 동작, 키보드 표시 시 입력창/버튼 가림 0건, 분할 파일 각 400줄 이하.

### Phase 3: 인사이트 · 지도 · 함께 · 설정 · 온보딩 리디자인 (예상 1.5주)
- **파일 분할 병행**:
  - `InsightsScreen.kt`(601줄) → `ui/screens/insights/` (`DailyInsightTab`, `WeeklyInsightTab`, `MonthlyInsightTab`, `ReflectionCard`).
  - `MapScreen.kt`(730줄) → `ui/screens/map/` (`MapFilterOverlay`, `MapMarkers`, `MapPlaceSheet`, `MapDarkFilter`).
  - `ShareScreen.kt`(656줄) → `ui/screens/social/` (`ShareAuthView`, `ShareGroupSetupView`, `GroupBoardCard`, `FeedItemCard` + Shimmer + 이미지 뷰어).
- **시각화 고도화**: `DailyClockView`(Now 라인 + 활성 구간 포커스), `StatsCharts`(Bezier + 그라데이션 + 툴팁 + `showCountMode`), `StatsCalendars`(주 시작 **월~일** 통일 + 폰트 1.5x 안전).
- **설정 & 온보딩**: `SettingsScreen`(그룹 리스트 + 미니 테마 프리뷰 카드 + `IconBadge`), `OnboardingScreen`(`HorizontalPager` + `verticalScroll` + UI 콜라주 + TimePicker).
- **완료 기준(Exit Criteria)**: 다크 모드 지도 눈부심 필터 적용, 주 시작 요일 통일, `1.5x` 글꼴 확대 시 캘린더·카드 잘림 0건, 분할 파일 각 400줄 이하.

### Phase 4: 멀티 서피스(위젯 · Wear OS) · 반응형 · 최종 QA (예상 1주)
- **홈 위젯**: `drawable/widget_bg.xml`, `values-night` 라이트/다크 대응, `Chronometer` 라이브 시계, `previewLayout`/`targetCellWidth`/`description`.
- **Wear OS**: AMOLED `#000000` + `Wear MaterialTheme` + `48dp` 버튼 + `PrimaryLayout` 원형 게이지 타일.
- **반응형(`WindowSizeClass`)**: 태블릿/폴더블 최대 폭 컨테이너(`720dp`) 및 `MapScreen` 좌우 2단 분할, `TodayScreen` 2열 Bento 옵션.
- **접근성 & 성능 검증**: 전 화면 `48dp` 터치 타깃 검증(잔여 23곳 → **0곳**), TalkBack 차트 요약/아이콘 중복 낭독 제거, `@Preview`(라이트/다크/큰 글씨) 주요 화면 스냅샷 검증, `testDebugUnitTest assembleDebug` + Baseline Profile/스크롤 프레임 드롭(Jank) 점검.

---

## 7. 정량 완료 지표 (KPIs & Exit Criteria)

| 지표 | 현재 (AS-IS) | 목표 (TO-BE) |
|---|---|---|
| WCAG AA (4.5:1) 미달 시맨틱 색 조합 | 9종 (`1.55~3.83:1`) | **0종** (전 조합 `5.02:1↑`) |
| `ui/theme/` 외 하드코딩 `Color(0x...)` | 24곳 | **0곳** (오버레이 스크림 토큰 제외) |
| `48dp` 미만 소형 `IconButton` | 23곳 | **0곳** |
| UI 크롬/타이틀 내 원시 유니코드 이모지 | 25건 | **0건** (UGC 소셜 리액션 제외) |
| 500줄 초과 UI 파일 수 | 7개 (`546~730줄`) | **0개** (권장 `≤ 400줄`) |
| 화면/상태 마이크로 애니메이션 & 햅틱 | `AnimatedVisibility` 2곳 / 햅틱 0건 | 주요 전환·완료·카운터·반응 **전면 적용** |
| `GlobalMiniTimerBar` 탭 커버리지 | 1/4 탭 (`Today`만) | **4/4 탭 전체** + 루트 리컴포지션 격리 |
| `MonthCalendar` / `HeatmapCalendar` 주 시작 | 일~토 vs 월~일 불일치 | **월~일(또는 설정) 100% 일치** |
| 폰트 스케일 `1.5x` / `360dp` / `800dp` 겹침·잘림 | 캘린더·온보딩·시트 취약 | **0건** |

---

## 8. 확정 의사결정 기록 (Finalized Decisions)

| 번호 | 항목 | 확정 결과 | 결정 근거 |
|---:|---|---|---|
| **1** | **브랜드 컬러 팔레트** | **C안 · Warm Stone & Deep Forest** *(사용자 확정)* | Dark `#101311/#141715/#52B788(onPrimary #071A11)` · Light `#F7F6F2/#FFFFFF/#1F6F50(onPrimary #FFFFFF)`. 전 토큰 대비 `5.02:1~16.90:1` 확보. 녹색 계열 `Primary`/`Success`는 아이콘·라벨로 이중 구분 |
| **2** | **한글 폰트 번들** | **Pretendard 정적 서브셋 4웨이트 번들** (`res/font/`) | 한글·영문 조화 및 `tnum` 숫자 품질 최상, 모던 리프레시 체감 효과 최대 (APK 약 +2~3MB, SIL OFL 라이선스) |
| **3** | **Android 12+ Dynamic Color** | **기본 OFF + `설정 > 화면 테마` 선택 토글** | C안 고유 톤을 기본 첫인상으로 보존하면서 사용자 맞춤 선택권 보장 |
| **4** | **홈 위젯 현대화 방식** | **1차 `RemoteViews` 폴리시 채택** | 신규 의존성·R8 리스크 없이 `20dp` 라운드/`values-night`/`Chronometer`/`previewLayout`/`targetCellWidth` 확보. Jetpack Glance는 추후 Kotlin 2.0 전환(`ADD-14`) 이후 단계로 분리 |
| **5** | **다크 모드 지도 타일** | **`osmdroid` `ColorMatrixColorFilter` 야간/저채도 필터** | 무료·오프라인 캐시 호환·외부 타일 서버 장애 및 API 키 부담 0. Warm Stone 다크 배경과 눈부심 없이 조화 |
| **6** | **앱 아이콘 리디자인** | **포함 교체 (`monochrome` 레이어 포함)** | 기존 네이비(`#1A1A2E`) 아이콘과 C안 톤 단절 방지. Deep Forest & Warm Stone 기하학 진행 링+체크 심볼 적용 |
| **7** | **Compose BOM 업그레이드** | **현 `compose-bom:2024.02.00` 유지 + 커스텀 `SegmentedPillBar`** | Kotlin `1.9.22`/Compiler `1.5.8` 고정 상태라 BOM 상향은 `ADD-14`에서 분리 처리해 UX 개편 리스크 차단 |
