# Phase 3 자세 인식 실험 개발 기록

## 일정과 Git 이력

날짜는 한국 표준시 기준이다. 기존 일지와 실험 기록에서 확인한 작업일을 Git 기록일과 구분했다. 결과를 전달받은 날짜만 확인되면 실기기 실행일은 미확인으로 남긴다. Phase 3-A부터 Phase 3-B-5-A까지는 [`experiment/pose-estimation`](https://github.com/kimdoyeon1234/FitMate-Extended/tree/experiment/pose-estimation) 브랜치에서 작업했다. Phase 3-B-5-A까지의 변경은 [PR #7](https://github.com/kimdoyeon1234/FitMate-Extended/pull/7)로 병합됐다. [병합 커밋 `fcf2cdf`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/fcf2cdf). 별도 Issue 번호는 미확인이다. 선행 CameraX 작업은 [PR #3](https://github.com/kimdoyeon1234/FitMate-Extended/pull/3)과 병합 [`485d3c9`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/485d3c9)에서 확인할 수 있다.

| 단계 | 시작일 | 구현·완료일 | 실기기 검증일 | 최종 검토일 | Git 기록 |
| --- | --- | --- | --- | --- | --- |
| Phase 3-A 기본 인식 | 2026-12-03 작업 기록 | 2026-12-03 구현·자동 검증 기록 | 미확인. 개발자 예비 검증 결과 있음 | 미확인 | 2026-12-04 [`4606450`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/4606450) · [`2df5830`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/2df5830) · [`662362b`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/662362b) |
| Phase 3-B-1 병목 계측 | 미확인 | 2026-12-04 기존 계측 기록 | 미확인. 기준선 수치는 후속 개발자 제공 | 미확인 | 2026-12-04 [`2df5830`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/2df5830) · [`22a919c`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/22a919c) · [`ee1e29c`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/ee1e29c) |
| Phase 3-B-2 가속 설정 | 미확인 | 정확한 구현일 미확인. 2026-12-04 기능·테스트 기록 | 미확인. Galaxy A51 후속 관측은 3-B-4 참고 | 미확인 | 2026-12-04 [`b7a125f`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/b7a125f) · [`45a14e2`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/45a14e2) · [`a529e54`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/a529e54) |
| Phase 3-B-3 자동 수집 | 미확인 | 정확한 구현일 미확인. 2026-12-04 기능·테스트 기록 | 미확인. Galaxy A51 후속 관측은 3-B-4 참고 | 미확인 | 2026-12-04 [`b7a125f`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/b7a125f) · [`29b53d7`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/29b53d7) · [`a529e54`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/a529e54) |
| Phase 3-B-4 측정 신뢰성 | 2026-12-04 구현 작업 기록, 최초 분석일 미확인 | 2026-12-04 구현·자동 검증, 2026-12-07 최종 보완·커밋 | 실행일 미확인. 2026-12-07 최종 검토에 개발자 결과 반영 | 2026-12-07 | [`f0c7ba9`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/f0c7ba9) · [`a009d2c`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/a009d2c) · [`ca24690`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/ca24690) |
| Phase 3-B-5 영상 입력과 전처리 | 2026-12-07 3-B-5-A 작업 기록 | A 완료, B는 구현 미착수 | A의 Galaxy A51 검증 참조 | A의 검토 참조 | 아래 하위 단계 참조 |
| Phase 3-B-5-A 영상 자동화 | 2026-12-07 | 2026-12-07 구현·전송 오류 수정·기준선 확보 | 2026-12-07 | 2026-12-07 결과 승인 | [`d230fbf`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/d230fbf) · [`1c14ab3`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/1c14ab3) · [`fead6fb`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/fead6fb) |
| Phase 3-B-5-B 성능 최적화 | 2026-12-07 | 2026-12-07~08 구현·검증 | 2026-12-07~08 Galaxy A51 | 2026-12-08 최종 채택 승인 | `experiment/pose-optimization`, 기준 `65470ae` |
| Phase 3-B-6 추가 모델 및 Phase 3-C 비교·선정 | 미착수 | 미착수 | 미실행 | 미실행 | 관련 커밋 미확인 |

## Phase 3-A 기본 자세 인식

- 날짜: 2026-12-03
- 기준: 개인 저장소 `main`의 `6743f5a`. CameraX PR #3 병합 커밋 `485d3c9`를 포함한다.
- 작업 브랜치: `experiment/pose-estimation`
- 승인 범위: 실시간 기본 인식, 모델 두 가지, 기본 성능 지표, 개발 규칙 및 로드맵 정리
- 실험 설계와 실기기 재현 방법: [실시간 자세 인식](../experiments/pose-estimation-comparison.md)
- 기술 선택 상태: [검토 중](../decisions/0002-pose-estimation.md)

### 기여와 검토

개발자가 제품 범위, 버전, Git 작업 순서와 검증 조건을 승인하고 Debug 화면 참고 이미지를 제공했다. Codex가 기존 CameraX 생명주기를 조사하고, 변형 격리·모델 자산 검증·두 SDK 어댑터·오버레이·통계를 구현하고, JVM 테스트와 문서를 작성했다. 실기기에서 개발자가 직접 확인하는 항목은 실험 문서의 절차에 기록했다.

### 검증 결과

| 항목 | 결과 |
| --- | --- |
| `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest :wear:assembleDebug --console=plain` | 성공. 세 작업 실행, 종료 코드 0. 6분 40초 |
| `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest -PposeExperiment=true --console=plain` | 성공. 최초 2분 23초. 최종 변경을 반영한 재빌드도 성공 |
| `PoseMetricsTest`, `PoseFrameGeometryTest`, `PoseWorkTest` | 실험 전용 신규 8개, 실패·오류·건너뜀 0개. 평균·P95, 회전·전면 미러링 순서, 측정 전환, 종료 전후의 작업과 버퍼 수명을 검증 |
| 일반 Debug APK와 `debugRuntimeClasspath` | 자세 SDK, Lite와 ML Kit 자세 모델 자산 제외 |
| 실험 Debug APK와 `debugRuntimeClasspath` | APK 최소 API 28, 대상 API 36. 두 SDK와 모델 포함. MediaPipe Lite 자산 크기 5,777,746바이트 및 SHA-256 일치 |
| `:app:processReleaseMainManifest :app:mergeReleaseAssets :app:mergeReleaseNativeLibs -PposeExperiment=true` 및 `releaseRuntimeClasspath` | 성공. 최종 재빌드와 함께 22초. Release 최소 API 25, 대상 API 36. Debug 카메라 권한·런처, 두 자세 SDK와 모델 자산이 제외됨 |
| `:app:checkDebugDuplicateClasses`, `zipalign -c -P 16 -v 4`, `llvm-objdump -p` | 중복 클래스 검사와 APK 16KB ZIP 정렬 통과. arm64-v8a·x86_64의 패키징 대상 네이티브 라이브러리 12개에서 LOAD 세그먼트가 모두 2¹⁴ 바이트 정렬 |
| 실기기 예비 검증 | 개발자가 두 SDK의 초기화·관절 인식 및 측정 UI를 확인했다. [예비 성능 기록](../experiments/pose-estimation-comparison.md). 후속 ADB 정상 연결 0대. 기기·OS, 실제 백엔드, 미실행 회귀와 장시간 안정성은 미검증 |

실험 Debug의 Guava는 일반 Debug와 같은 `33.3.1-android`, Dagger 런타임은 일반 Debug와 같은 `2.59`다. Release Dagger는 `2.57.1`이다. MediaPipe의 protobuf-javalite는 `4.26.1`로 해석됐다. DataTransport는 API `3.0.0`과 backend·runtime `3.1.0`이 선택됐다. Gradle 버전 해석, 중복 클래스 검사, 네이티브 병합 및 APK 조립에서 충돌이 발생하지 않았다. 런타임 바이너리 호환성은 두 SDK를 실기기에서 초기화하여 확인한다.

초기 Gradle 실행에서 기존 CameraX 검증 때와 같은 SDK XML 3/4 도구 버전 경고가 표시됐다. SDK가 영구적으로 응답하지 않는 경우 시간 초과 상태를 표시하고 해당 프레임을 보유한 채 안전한 완료를 기다린다. 실제 완료가 지연되는 동안 후속 엔진은 직렬 작업 대기열에서 기다린다.

## Phase 3-B-1 병목 계측 · 2026-12-04

Codex가 실험 Debug 경로에 단계별 나노초 마크, 고정 메모리 통계, 필수 관절 집계, 카메라 전용 기준선, 세부 계측 비교 토글 및 JVM 테스트를 추가했다. 두 모델과 CameraX의 버전, 입력 처리 및 SDK 호출 모드를 유지했다. [계측 정의와 실기기 프로토콜](../experiments/pose-estimation-comparison.md#phase-3-b-1-기준선-프로토콜)

- 일반 Debug 및 기존 JVM 테스트 명령 `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest --console=plain` 성공.
- 실험 Debug 및 JVM 테스트와 Release 산출물 확인 명령 `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest :app:processReleaseMainManifest :app:mergeReleaseAssets -PposeExperiment=true --console=plain` 성공. Release 매니페스트 최소 API 25, 대상 API 36 확인.
- ADB 정상 연결 기기 0대. 기기 모델·Android 버전·API 수준, 실기기 모델·렌즈 전환, 실제 백엔드, 계측 설정에 따른 성능 및 장시간 메모리·발열은 미검증이다.

## Phase 3-B-2 하드웨어 가속

개발자가 제공한 예비 계측에서 SDK 평균 지연은 MediaPipe Lite 144.0 ms, ML Kit Base 71.7 ms였다. 회전(24.7 / 21.6 ms), Bitmap 복사(3.4 / 3.0 ms), 워커 대기(0.6 / 0.6 ms)보다 커서 이 단계의 실험 변수로 가속 설정을 선택했다. [네 가지 조건과 실기기 프로토콜](../experiments/pose-estimation-comparison.md#phase-3-b-2-하드웨어-가속-비교)

Codex가 가속 선택과 세션 재생성, SDK 초기화 및 첫 추론 시간 표시, 가속별 어댑터 생성과 회귀 테스트를 구현했다. 기존 워커에는 유휴 스레드 교체 가능성이 있었으므로 안정적인 단일 추론 스레드를 사용하고 MediaPipe GPU 어댑터에서는 생성 스레드와 호출·종료 스레드가 같은지 확인한다. 기존 한 건 처리, 세션 폐기, 버퍼 보유 정책을 유지한다. GPU 초기화 실패는 원인을 UI에 표시하고 사용자가 CPU를 직접 선택할 수 있게 했다. ML Kit CPU_GPU 선호 조건은 실제 GPU 실행 주장과 구분한다.

- `./gradlew.bat :app:assembleDebug :wear:assembleDebug :presentation:workout:testDebugUnitTest --console=plain` 성공.
- `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest :app:processReleaseMainManifest :app:mergeReleaseAssets :app:mergeReleaseNativeLibs -PposeExperiment=true --console=plain` 성공. 가속 요청별 팩터리, 처리 스레드 일관성, 폴백 없이 GPU 실패 전달과 명시적인 CPU 재선택, ML Kit 표시 문구를 JVM에서 검증했다.
- 실험 옵션을 켠 Release 런타임 의존성에서 자세 SDK 0건을 확인했다. Release 병합 자산에 MediaPipe Lite와 ML Kit 자세 모델이 없다. ADB 정상 연결 기기는 0대였다.
- 실기기 MediaPipe GPU 생성·첫 결과, ML Kit 가속 선택 여부, 모델·렌즈 전환 및 화면 이탈 시 네이티브 해제, 동일 조건 반복 측정은 미검증이다. GPU 개선율은 실기기 결과 확보 후 산출한다.

## Phase 3-B-3 실기기 벤치마크 데이터 수집

Codex가 Phase 3-B-2의 가속 조건과 프레임 처리 경로를 유지한 채 자동 워밍업·측정·반복, 기기 경계 표본, P99 및 자세 좌표의 시간적 변동, 종료 상태 저장, Android 파일 선택기를 통한 JSON 내보내기를 구현했다. 실기기 성능 비교와 결과 해석은 측정 데이터 수집 이후에 진행한다. [정의·통제 조건·수집 절차](../experiments/pose-benchmark.md)

- `./gradlew.bat :app:assembleDebug :wear:assembleDebug :presentation:workout:testDebugUnitTest --console=plain` 성공.
- `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest :app:processReleaseMainManifest :app:mergeReleaseAssets -PposeExperiment=true --console=plain` 성공. 신규 JVM 테스트에서 시간 창, 첫 프레임 신호, CPU 표본 구간, P99, 관절 안정성 및 해상도 변경을 검증했다.
- 실기기의 자동 5회 실행, 열·CPU·PSS 읽기, SAF 내보내기, 네이티브 가속 및 성능 실측은 미검증이다. 원본 프레임이나 임의 성능 수치를 결과로 추가하지 않았다.

## Phase 3-B-4 준비 상태 및 측정 신뢰성

개발자가 Galaxy A51의 수동·자동 결과를 제공했다. Codex는 시작 버튼의 가드 차이, 빈 정상 반환을 워밍업 기준으로 썼던 점, 수동 결과가 저장되지 않던 점과 동일 엔진 재사용을 확인했다. 기존 예비 결과는 [Galaxy A51 기록](../experiments/pose-estimation-comparison.md#phase-3-b-4-galaxy-a51-예비-관측)에 실패·저검출 회차와 함께 기록했다. 검출률 변화의 실제 원인은 미확인이다.

코드는 엔진 상태와 공통 준비 조건, 두 워밍업 정책, 1회·5회 및 엔진 교체 정책, v2 실행 상태와 진단, 수동·자동 결과의 공통 저장, 선택 JSON 내보내기를 구현했다. 자동 종료 시 60초 시점 통계를 고정하여 PSS를 읽는 동안 중단되더라도 이미 고정된 값으로 결과를 만든다. 준비 시간은 SDK 생성과 큐 대기를 분리하며 기존 10초 초기화 제한을 유지한다.

- `./gradlew.bat :app:assembleDebug :wear:assembleDebug :presentation:workout:testDebugUnitTest --console=plain` 성공.
- `./gradlew.bat :app:assembleDebug :presentation:workout:testDebugUnitTest :app:processReleaseMainManifest :app:mergeReleaseAssets -PposeExperiment=true --console=plain` 성공. 초기 실험 빌드에서 회차 표시 문자열의 Kotlin 보간 오류를 수정한 후 다시 통과했다.
- 신규 JVM 검증은 초기화·첫 반환·첫 유효 상태, 두 워밍업 정책과 제한 시간, 회차 선택·미실행, 중복 종료 권한 획득 방지 및 v1/v2 선택 JSON 직렬화 경계를 다룬다. 실기기의 네이티브 초기화·재생성·표시 정합성과 실제 파일 선택기 저장은 [재검증 절차](../experiments/pose-benchmark.md#galaxy-a51-재검증)에 남겼다.
- 신규 신뢰성 JVM 테스트 7개 성공. 실험 옵션을 활성화한 Release 런타임에서 자세 SDK 의존성 0건과 MediaPipe·ML Kit 모델 병합 자산 제외를 확인했다. ADB 연결 기기가 없어 새 APK의 Galaxy A51 실기기 재검증을 실행하지 못했다.

### Phase 3-B-4 최종 검토

- 개발자가 Galaxy A51에서 수동 측정 4조건의 JSON v2 저장, 빈 포즈와 유효 자세 워밍업 분기, MediaPipe GPU delegate 요청의 재사용·재생성 15회, ML Kit CPU 선호 반복 중단을 직접 확인했다. [실측 및 미확인 항목](../experiments/pose-benchmark.md#galaxy-a51-최종-실기기-기록)
- Codex는 초기화 제한, 타임스탬프 기준, 중단 PSS, 버튼 준비 조건, 종료 통계, 엔진 해제 및 JSON 호환 경로를 검토했다. 화면 갱신 코루틴이 종료 후 스냅샷을 다시 게시할 수 있는 경계를 보완하고, 기존 워밍업·초기화 한도와 v2 필드 의미를 유지했다.
- 기존 검출률 급증은 이번 실험에서 재현되지 않았다. 실제 가속 백엔드와 당시 원인은 미확인으로 유지한다. 후속 성능 최적화에서는 SDK 지연과 프레임 전처리 지연을 분리해 동일 조건으로 비교한다.

## Phase 3-B-5-A 영상 기반 자동 벤치마크

- **문제 정의 · 개발자** — 카메라 앞에서 같은 운동을 반복하고 모델·가속을 바꾸며 결과를 직접 내보내는 방식은 시간이 많이 들고 입력 자세·타이밍을 일정하게 유지하기 어려웠다. 개발자가 동일한 로컬 MP4를 재생하는 자동 벤치마크, ADB 실행·결과 회수, 실시간과 최대 처리량의 분리를 제안했다.
- **설계와 검토 · 대화** — 개발자가 지정한 네 조건을 유지해 자동화 자체를 검증한 뒤 최적화하기로 했다. 설계 응답에서 MediaExtractor/MediaCodec으로 프레임을 순차 제공하고 기존 추론·계측·JSON v2를 재사용하는 방식을 구체화했다. 실시간은 마감 초과 누락을, 최대 처리량은 동일 프레임의 검출 범위를 비교하도록 구분했다. 검토 과정에서 개발자는 실시간 모드의 제출 부분집합 차이를 지적하고 동일 프레임 판정에는 최대 처리량 결과를 우선하도록 지정했다.
- **구현과 오류 해결 · Codex** — 실험 Debug 전용 영상 입력, PowerShell 자동화, 프레임 스케줄링 테스트를 구현하고 일반·실험 Debug와 Wear 빌드, JVM 테스트, Release 격리를 검증했다. 첫 USB 실행에서 Windows 표준 입력 경로가 일부 바이트만 전달해 해시 검사가 실패했다. USB ADB 파일 전송과 기기 내부 복사로 수정한 뒤 SHA-256 일치와 임시 입력 정리를 확인했다.
- **실측과 채택 근거 · 개발자와 Codex** — 개발자가 Galaxy A51과 기준 영상을 제공하고 실측을 승인했다. Codex가 스모크 8건과 전체 영상 8건을 실행해 JSON·CSV를 수집했다. 최대 처리량에서 네 조건이 같은 1,531프레임을 처리했다. 결과 비교에서는 유효 검출률과 정확도를 구분하고, 실제 백엔드는 미확인으로 유지했다. 실시간과 최대 처리량을 각각 유지한 이유는 입력 마감과 동일 프레임 비교를 한 측정으로 설명하기 어렵기 때문이다. [실행 절차·실측·지표 정의](../experiments/pose-video-benchmark.md)
- **다음 단계 판단 · 개발자 승인** — 세 조건에서 평균 지연 비중이 가장 큰 YUV→Bitmap 변환을 첫 최적화 후보로 정리한 뒤 개발자가 구현과 기준선을 승인했다. 다른 기기·영상의 재현성, 반복 편차, 백엔드 확인, 정답 관절 좌표 검증은 남아 있다. Phase 3-B-5-B에서는 입력과 판정 정책을 유지하면서 픽셀 결과, 지연, 검출 및 누락률의 전후 차이를 검증할 예정이다.

## 단계별 설계 채택과 범위 결정

이 기록에서 **대화 설계·검토**는 개발자와 AI가 대화에서 판단한 범위를 뜻한다. 별도 ChatGPT 작업과 Codex 응답을 구분할 근거가 없는 구간은 개별 기여를 미확인으로 둔다. 구현과 자동 검증은 해당 작업에서 확인한 Codex 기여만 기록한다.

| 단계 | 개발자의 관측·제안 | 설계 검토와 채택·범위 판단 |
| --- | --- | --- |
| 3-A | 기본 인식에 필요한 Lite와 Base부터 구현하고 기존 운동·워치와 분리하도록 범위를 승인했다. | Debug에서 두 모델과 공통 입력·계측을 먼저 검증했다. 구현 기반을 확인한 뒤 병목 계측으로 넘어갔고 추가 모델과 최종 선택은 보류했다. [실험 설계](../experiments/pose-estimation-comparison.md) |
| 3-B-1 | 예비 실측에서 두 모델 모두 15 FPS·P95 100ms 목표에 못 미침을 확인하고 처리 구간 계측을 요청했다. | SDK, 복사, 회전, 워커 대기와 UI를 분리하는 방향을 채택했다. 가속과 해상도 변경을 제외해 기준선을 보존했다. 다음 가속 실험은 계측에서 SDK 구간이 가장 컸다는 관측을 근거로 정했다. |
| 3-B-2 | SDK 추론과 결과 대기의 비중을 확인하고 가속 설정만 바꿔 비교하도록 요청했다. | GPU 초기화 실패를 별도 조건으로 보존하고 자동 CPU 폴백을 제외했다. 카메라 전처리·해상도·SDK 호출 모드는 유지하고, 실제 백엔드를 확인하지 못한 요청에는 확인 상태를 붙였다. |
| 3-B-3 | 기기·발열·촬영 조건을 통제하고 10초 워밍업·60초 측정·5회 반복을 자동으로 저장하는 방향을 승인했다. | 회차 상태와 실패를 보존하는 JSON을 채택했다. 이 단계의 자동 검증에서 확인하지 못한 실기기 동작은 후속 확인으로 남겼다. |
| 3-B-4 | GPU 선택 후 버튼 상태 차이, 회차별 검출률 급증, 수동 기록 누락을 보고하고 두 워밍업 정책과 재생성 비교를 요청했다. | 기존과의 비교를 위해 첫 정상 반환 모드를 유지하면서 첫 유효 검출 기준을 추가했다. 실패·중단을 보존하고 v1 기록을 유지했다. 재검증에서 급증이 재현되지 않아 원인을 확정하지 않았고, 수동 반복의 제약을 해결하기 위해 영상 자동화로 넘어갔다. |

## Phase 3-B-5-B 자세 인식 파이프라인 최적화

- **일정·Git** — 2026-12-07에 시작해 벌크 변환과 첫 검증을 구현했다. 12월 8일에는 순차 검증과 동일 경로 대조를 보완하고 전체 실기기 결과를 수집했다. 개인 저장소의 [PR #7](https://github.com/kimdoyeon1234/FitMate-Extended/pull/7)과 [PR #8](https://github.com/kimdoyeon1234/FitMate-Extended/pull/8) 병합이 포함된 [기준 `65470ae`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/65470ae)에서 로컬 `experiment/pose-optimization` 브랜치를 생성했다. 이번 작업의 Issue·PR은 확인된 번호가 없고 작업 커밋은 생성 전이다.
- **문제 정의와 결정 · 개발자** — Galaxy A51 기준선에서 영상 YUV→Bitmap이 조건별 약 127~149ms 걸린 점을 근거로 SDK 교체보다 자체 전처리를 먼저 개선하도록 지정했다. 동일 MP4·워밍업·1,531프레임을 사용하고, 영상 결과와 CameraX 개선 주장을 독립적으로 검증하도록 범위를 정했다.
- **대화 설계·검토와 구현 · Codex** — 행 단위 버퍼 읽기, 색 항 룩업 및 배열 재사용을 선택했다. 기존 변환과 비교할 실험 옵션을 유지하고, 픽셀 비트 비교 및 관절 최대·RMS 거리 검증을 구현했다. 회전 통합, SDK 직접 입력, 외부 라이브러리 및 Bitmap 풀은 실측 비중·포맷·수명 변경 비용을 고려해 보류했다. CameraX는 RGBA 입력을 유지하고 회전 함수와 프레임 내 좌표 임시 배열만 공용화·재사용했다. 별도 ChatGPT 작업 이력은 미확인이다.
- **오류와 대응** — 교차 호출 검증에서 MediaPipe 두 조건은 통과했으나 ML Kit 두 조건은 픽셀이 일치해도 좌표가 달랐다. 엔진을 하나씩 순서대로 실행하는 검증으로 변경하고, 동일 변환을 두 번 수행하는 대조 옵션을 추가했다. 최초 실패 값도 보존했다. 첫 전체 실시간 MediaPipe CPU 회차의 SDK 지연 급증은 분리해서 기록했다.
- **검증과 다음 단계** — 2026-12-08 전체 실측과 보충 검증을 마쳤다. 최대 처리량에서 변환 평균이 33.3~37.4% 감소하고 유효 FPS가 19.9~28.1% 증가했다. 회전 후 픽셀은 스모크 전 프레임에서 일치했고, 최대 처리량의 유효 검출률과 필수 관절 검출률은 떨어지지 않았다. ML Kit의 0.5px 좌표 기준은 같은 기존 변환을 두 번 실행한 대조에서도 충족하지 못했다. 기본 변환은 유지하고 벌크 변환은 선택 실험 경로로 둔다. CameraX 실기기 성능, 실제 백엔드, 최대 메모리, 꼬리 지연 재현성은 미검증으로 남겼다. 추가 모델 연동은 수행하지 않았다. [실측 및 판정](../experiments/pose-video-optimization.md)

### 2026-12-08 최종 채택 검토

- **개발자 판단** — 전체 영상을 다시 반복하기보다 ML Kit 좌표 변동, MediaPipe GPU 요청의 꼬리 지연, MediaPipe CPU의 메모리와 비정상 회차를 우선 분리해서 확인하도록 범위를 정했다.
- **설계·검토와 Codex 검증** — 기존 최대/RMS 집계로는 분포를 재구성할 수 없어 짧은 ML Kit 기존–최적화·기존–기존 대조에 평균·중앙값·P95·관절별 집계를 추가했다. GPU 꼬리와 CPU 메모리는 기존 JSON과 ADB 이벤트 기록을 우선 검토했다. 별도 ChatGPT 작업 이력은 미확인이다.
- **관측과 조치** — 비정상 실시간 회차의 초기 Activity 중지와 종료 직전 화면 켜짐 이벤트를 확인했다. 영상 Activity에 실행 중 화면 유지와 시작·종료 잠금·전력·ART GC 표본을 추가했다. 역사적 지연의 인과관계와 CameraX 실기기 성능은 미검증이다.
- **개발자 승인과 종료 판단 · 2026-12-08** — 벌크 변환은 최대 처리량을 개선했지만 ML Kit의 좌표 재현성, MediaPipe GPU 요청의 꼬리 지연, CameraX 실기기 성능이 기본 경로 교체를 뒷받침할 수준으로 검증되지 않았다. 선택 실험 옵션으로 두고 기본값은 기존 변환으로 유지하기로 승인했다. 기존–기존 대조에서도 픽셀은 일치하고 0.5px를 넘는 좌표 차이가 발생해 변환 경로만의 영향으로 귀속할 수 없었다. 0.5px 기준은 유지했다.
- **화면 상태 논의** — 개발자는 실시간 MediaPipe CPU 본 측정이 332.4초로 늘고 재측정에서는 재현되지 않은 배경을 검토하면서 화면 잠금과 꺼짐의 영향을 질문했다. Codex는 시작 직후 Activity pause·stop과 종료 직전 화면 켜짐 이벤트를 확인하고, 실행 중 화면 유지 플래그 및 화면·잠금·절전·GC 표본을 추가했다. 당시 잠금 전환 시각과 화면 상태가 SDK 지연을 유발했는지는 미확인이다.
- **다음 단계와 남은 작업** — 동일 프레임과 기존 변환을 고정하면 전처리 변경의 영향을 섞지 않고 Phase 3-B-6에서 모델을 비교할 수 있어 그 경로를 사용하기로 했다. 전체 영상은 이미 양 모드에서 네 조건을 수집했고, 짧은 기존–기존 대조에서도 좌표 변동이 관측돼 추가 전체 반복으로 원인을 분리하기 어려웠다. 개발자가 추가 실험 종료를 승인했다. ML Kit 좌표 재현성, GPU 요청 꼬리 지연, CameraX 실기기 성능을 후속 검증으로 이관했다.
- **후속 안정성 항목** — 동기 SDK 반환이 지연돼도 벤치마크 호스트가 실행 한도를 적용하고, 시간이 초과되면 실패 상태·원인과 이미 확보한 결과를 보존할 수 있도록 외부 타임아웃 및 기록 정책을 검증할 필요가 있다. 기존 호스트 시간 제한의 실패 처리 범위를 포함해 검토할 항목이며 이번 단계에서 추가 구현하지 않았다. [최종 검토와 실측](../experiments/pose-video-optimization.md#최종-검토--2026-12-08)
