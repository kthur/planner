# Planner - Android & Wear OS 목표·시간 기록 앱

목표 설정, 오늘의 실행 계획, 실시간 타이머, 통계/회고, 위치 기록, 그룹 공유, Wear OS 연동을 제공하는 Android 앱입니다.

## 주요 기능 및 화면 구성 (4탭 IA + 설정)

- **오늘 (`today`)**: 오늘의 실행 계획(`PlanItem`), 이월 항목, 상시 미니 타이머(일시정지·재개·60초 미만 저장 확인), 빠른 템플릿, 당일 기록 타임라인
- **목표 (`goals`)**: `DAILY` / `WEEKLY` / `MONTHLY` / `CUSTOM` 기간 및 `DURATION` / `COUNT` / `BOTH` 목표 관리, 실시간 페이스 진단, 자동 달성 및 그룹 목표 공유
- **인사이트 (`insights`)**: 일간·주간·월간 통계, 12시간 시계(`DailyClockView`), 히트맵/월간 캘린더, 주간·월간 회고(`Reflection`), GPS 지도(`MapScreen`, osmdroid 클러스터링)
- **함께 (`social`)**: Firebase Auth 로그인, 그룹 생성/초대코드 가입·탈퇴, 공유 피드 및 이모지 반응, 그룹 목표 챌린지, 사진 업로드(Firebase Storage)
- **설정 (`settings`)**: 라이트/다크/시스템 테마, 카테고리·템플릿 관리, GPS/위치 공유, 정확 시각 리마인더 및 스트릭 보호 알림, 캘린더 연동, JSON v3 백업/복원 및 CSV 내보내기(수식 인젝션 방어)
- **Wear OS (`:wear`)**: 타이머 제어, 카테고리별 빠른 기록(`DURATION`/`COUNT`/`EVENT`), 타일(`ActivityTileService`), 컴플리케이션(`TodayTimeComplicationService`), 휴대폰 Data Layer 동기화
- **홈 위젯**: `GoalWidgetProvider` (오늘 누적 시간 및 상위 목표 진행률)

## 기술 스택

| 항목 | 사용 기술 |
|---|---|
| Language | Kotlin 1.9.22 |
| UI | Jetpack Compose (BOM 2024.02.00) + Material3 / Wear Compose 1.3.0 |
| Architecture | MVVM + Domain UseCases + `StateFlow` (`collectAsStateWithLifecycle`) |
| Local DB / Prefs | Room 2.6.1 (Schema v16, KSP 1.9.22-1.0.17) + DataStore Preferences |
| Background | WorkManager (`CloudSyncWorker`, `InactivityCheckWorker`) + Foreground Service (`TrackerService`) |
| Cloud | Firebase Auth, Firestore (`firestore.rules`, `firestore.indexes.json`), Storage (`storage.rules`), FCM, Crashlytics |
| Map | osmdroid 6.1.18 |
| Build | Gradle 8.10.2 KTS + AGP 8.7.3 (compileSdk/targetSdk 35, minSdk 26, JDK 17) |
| CI/CD | GitHub Actions (`.github/workflows/android-build.yml`) |

## 프로젝트 구조

```text
app/src/main/java/com/planner/tracker/
├── data/          # Room 엔티티/DAO/AppDatabase(v16), Repository, BackupCodec, CsvExport, CloudService, WearDataManager
├── domain/        # GoalProgressUseCase, InsightsUseCase, PlanUseCase, SyncManager, TrackingManager, TimeUtils
├── viewmodel/     # PlannerViewModel, ExportViewModel, Streaks
├── ui/            # theme, components, screens (Today, Goals, Insights, Map, Share, Settings, Onboarding)
├── workers/       # CloudSyncWorker, InactivityCheckWorker
├── widget/        # GoalWidgetProvider
├── TrackerService.kt
├── WearService.kt
└── PlannerFirebaseMessagingService.kt

wear/src/main/java/com/planner/tracker/wear/
├── WearMainActivity.kt
├── presentation/  # WearApp, WearViewModel, WearService
├── tile/          # ActivityTileService
└── complication/  # TodayTimeComplicationService
```

## 빌드 및 테스트

### Gradle
```bash
# 단위 테스트 및 Debug APK 빌드 (:app, :wear)
./gradlew testDebugUnitTest assembleDebug

# Release APK / AAB 빌드
./gradlew assembleRelease bundleRelease
```

### SQLite 인덱스 점검 (Node 22.13+)
```bash
node tests/date-index.mjs
```

### Firestore 보안 규칙 테스트 (Node 18+ & Firebase Emulator)
```bash
npx -y firebase-tools@latest emulators:exec --non-interactive --only firestore --project demo-planner "node tests/firestore.mjs"
```

## 문서

- [docs/추가_개선_계획안.md](docs/추가_개선_계획안.md) — 최신 코드 감사 및 `ADD-01`~`ADD-16` 개선 계획
- [docs/UX_기능_개선_계획안.md](docs/UX_기능_개선_계획안.md) — 4탭 IA 및 UX 전면 개편 설계 문서

## 요구 사항

- Android Studio (AGP 8.7.3 지원 버전)
- JDK 17
- Android SDK 35
- Gradle 8.10.2 (Wrapper 포함)

## 라이선스

MIT
