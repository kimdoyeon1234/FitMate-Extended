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
| Phase 3-B-6 전체 모델 비교 | 2026-12-08 | 2026-12-08~13 구현·측정, 2026-12-14 PR 준비 재개 | 2026-12-08·13 Galaxy A51 | 개발자 PR 검토·최종 모델 채택 대기 | `experiment/pose-model-comparison`, 기준 `b02e1d4` |
| Phase 3-C 비교·선정 | 2026-12-14 | 개발자가 Base CPU 선호를 1차 적용 대상으로 채택 | Phase 3-B-6 Galaxy A51 관측을 근거로 사용 | 2026-12-14 | [이슈 #13](https://github.com/kimdoyeon1234/FitMate-Extended/issues/13), [ADR 0003](../decisions/0003-pose-model-selection.md) |
| Phase 3-D CameraX 회전 검증 | 2026-12-14 | 실험 Debug A/B 옵션 구현 | 2026-12-14 A51 A/B 완료, 동일 입력 동등성 미확인 | 2026-12-15 검토 종료, Bitmap 유지 | `perf/pose-camera-rotation`, 기준 `2bdd1b9` |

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

## Phase 3-B-6 전체 자세 인식 모델 비교

- **일정·Git** — 2026-12-08 KST에 시작했다. 개인 저장소 [PR #10](https://github.com/kimdoyeon1234/FitMate-Extended/pull/10)의 병합과 작업 트리를 확인하고 [기준 `b02e1d4`](https://github.com/kimdoyeon1234/FitMate-Extended/commit/b02e1d4)에서 로컬 `experiment/pose-model-comparison` 브랜치를 만들었다. 이 비교 기록은 [기준 대비 브랜치 이력](https://github.com/kimdoyeon1234/FitMate-Extended/compare/b02e1d4...experiment/pose-model-comparison)에서 확인한다.
- **문제와 개발자 결정** — 기본 경로를 고정한 채 Lite·Full·Heavy·Base·Accurate와 CPU·GPU 요청을 비교하되, SDK 장시간 대기와 영상 반복 비용을 관리하도록 요구했다. 속도, 필수 관절 가용성, 좌표 재현성, 리소스 및 서비스 적용성을 구분하고 Phase 3-C 채택은 개발자 검토 이후로 남겼다.
- **설계·구현 · Codex** — 10조건 스모크 뒤 정상 조건만 전체 최대 처리량으로 측정하고, 후보를 좁혀 실시간을 확인하는 절차와 정규화를 먼저 문서화했다. 같은 SDK 버전과 실험 Debug 격리를 유지했다. 외부 호스트 초기화·무진전·전체 시간 제한, 원자적 부분 체크포인트, 프레임 ID·PTS 지문과 로컬 관절 거리 집계를 추가했다. 별도 ChatGPT 작업 이력은 미확인이다.
- **기술 판단** — ML Kit Base와 Accurate를 같은 APK에서 중복 클래스 검사와 실기기 스모크로 확인했다. 실기기 Full·Heavy GPU 요청의 초기화가 기존 10초 근처 또는 그 이상이므로 CameraX 실험 경로에서만 각 30초·60초 한도를 부여했다. 기존 영상 YUV 변환과 엔진 직렬 소유권을 유지했다. [실험 프로토콜 및 검증](../experiments/pose-model-comparison.md)

### 2026-12-13 재개 기록

- **작업 정보** — Phase 3-B-6, `experiment/pose-model-comparison`, 재개 확인 2026-12-13 19:22 KST. Codex가 Android Studio 도구로 작업 트리, 러너, ADB와 집계 JSON을 검증했다. 개발자의 프롬프트 요약은 «중단된 모델 비교를 기존 조건으로 이어가고, 판단 근거와 작업 재개 지점을 보존»이다.
- **문제와 예상** — 이전 모니터가 사용량 제한 응답을 받아 중단됐다. 시험 프로세스도 끝났는지는 별도 확인이 필요했다. 완료 행과 체크포인트를 비교하면, 다시 수행할 조건과 기존에 재사용할 결과를 구분할 수 있다고 판단했다.
- **제안과 실행** — Codex는 진행 메시지 대신 디스크의 조건별 결과를 복구 근거로 삼았다. 스모크 10조건과 전체 성공 4조건을 확인했고 동일 소스, 후보/완료 ID·PTS 지문 및 프레임 수를 대조했다. 예상과 달리 디스크에는 Heavy CPU의 무진전 타임아웃과 이후 5개 호스트 ADB 오류도 남아 있었다. 타임아웃 원인은 미확인이다. 실패 기록과 기존 산출물을 그대로 유지했다.
- **재개 상태** — 미완료는 Heavy CPU/GPU와 Base·Accurate 각각의 CPU/CPU_GPU다. 재개 확인 시 ADB 기기와 실행 중인 러너는 없었다. USB 연결을 확인하면 기존 APK 검증과 같은 조건으로 이 6개만 새 폴더에서 실행한다. 기존 원본은 로컬 결과 루트의 `a51-model-comparison/smoke` 및 `a51-model-comparison/throughput`에 있다. [실측 및 재개 조건](../experiments/pose-model-comparison.md#2026-12-13-kst-작업-재개-체크포인트)
- **Checkpoint A · 개발자 결정** — 2026-12-13 응답에서 반응성을 우선하고 유효 검출 15 FPS 이상, 전체 파이프라인 P95 100ms 이하를 초기 목표로 확정했다. 목표를 충족한 경우 필수 관절 검출과 좌표 흔들림을 함께 검토한다. 모두 미달하면 임의로 목표를 조정하지 않고 방향을 다시 묻는다. Galaxy A51을 기준 기기로 유지하며 지원 범위·대체 방식은 데이터 확보 후 결정한다. 일부 실측을 확인한 이후의 결정임을 기록한다.
- **개발자 제안 → Codex 문헌 검토** — 개발자가 먼저 실루엣으로 사전 위치와 방향을 안내하고, 일시 누락 시 판정을 보류하며 지속 누락 시 재정렬을 안내하자고 제안했다. 이후 Codex가 지정 논문의 프레이밍·개별 보정과 가림 연구의 근거를 검토했다. 가까운 쪽/가려진 쪽의 분리 집계, 운동별 핵심·보조 관절 및 추가 검증표는 Codex 후속 제안이다. 가이드 구현·교정 임계값·최종 모델과 실행 방식은 개발자 판단 대기다. [제품 평가 방향과 문헌](../decisions/0002-pose-estimation.md#2026-12-13-checkpoint-a--개발자가-확정한-제품-평가-방향)
- **자동 검증과 재개** — 일반 Debug·Wear OS·일반 JVM과 실험 Debug·중복 클래스 검사·실험 JVM·Release 매니페스트/자산 작업이 통과했다. JVM 산출물의 가속 조건 4건, 프레임 시퀀스 3건, 벤치마크 신뢰성 7건은 각각 오류·실패 0건이었다. 최초 재개 명령은 중복 실행·덮어쓰기 우려로 자동 승인 검토에서 차단됐다. Codex는 호스트 러너·기기 Activity·대상 폴더를 읽기 전용으로 대조한 후 새 폴더 존재와 활성 러너를 확인하는 가드로 재개했다. 입력 SHA-256이 기존과 동일함을 확인했다. 새 결과 위치는 로컬 결과 루트의 `a51-model-comparison/throughput-resume-20261213`이다. 완료·타임아웃 목록은 기존 결과와 합쳐 검토한다.
- **재개 1차 확인** — Heavy CPU 재실행은 후보·완료 1,531프레임의 ID/PTS 지문이 기존 4조건과 일치했고 유효 검출 1.25 FPS, 전체 평균 793.52ms, P95 848ms를 기록했다. 이전 타임아웃 행은 별도 원본으로 보존했다. Heavy GPU 요청도 1,531프레임을 완료해 3.38 FPS를 기록했다. 두 Heavy 조건의 좌·우 필수 관절 검출률은 이 영상에서 Lite보다 낮았다. 모델 크기만으로 관절 가용률의 우위를 판단할 수 없음을 이 사례가 보여 줬다. 이후 ML Kit 4조건도 완료해 원본 4건과 재개 6건을 합쳤다. 같은 후보·완료 ID/PTS 지문, 각 1,531프레임, 화면·절전·잠금·열 상태 경계 표본을 확인했다. 초기 목표를 충족한 조건이 없었으므로 목표를 그대로 두고 실시간 검증 방향을 개발자에게 요청했다. 가장 빠른 영상 조건인 Lite GPU 요청과 양측 필수 관절 가용률이 높은 Base CPU를 후속 검증 후보로 제시했다. 후보는 이후 Checkpoint B/C에서 승인됐다. 최종 모델 ADR은 개발자 판단 대기다. [10조건 비교표](../experiments/pose-model-comparison.md#전체-구간-실측--1010)
- **자동화 근거** — 이전에는 조건별 실행 상태, 프레임 수 및 입력 동일 여부를 사람이 맞춰 봐야 했다. 러너의 행별 JSON·CSV와 체크포인트로 완료·누락을 구분하고 프레임 지문으로 결과를 검증했다. 호스트 연결 장애가 나면 본구간 지표를 복구할 수 없고, 별도 배치에서 원좌표가 정리되면 교차 배치 거리 집계를 만들 수 없다. 시간 절감률은 측정하지 않았다.

#### 채용 지원용 증빙 인덱스

팀 졸업프로젝트는 FitMate의 운동 루틴 추천과 워치 연동을 포함했다. 이 기록의 자세 인식 비교·벤치마크는 졸업 이후 개인 확장이다.

| 증빙 | 위치와 확인할 역량 |
| --- | --- |
| 개발자 요청 요약·AI 제안·개발자 판단 | 이 문단과 바로 앞의 Phase 3-B-6 기록에서 요구사항 분해, 권한 경계 및 검증 근거를 확인한다. 대화 원문 대신 확인 가능한 기록을 요약했다. |
| 코드 변경·테스트 | 기준 `b02e1d4` 대비 브랜치 diff와 `presentation/workout/src/testPoseExperiment`에서 모델 연동, 엔진 경계 및 프레임 검증을 확인한다. [커밋 비교](https://github.com/kimdoyeon1234/FitMate-Extended/compare/b02e1d4...experiment/pose-model-comparison)에서 변경 단위를 확인한다. |
| 실패·자동화 증빙 | `scripts/run-pose-video-benchmark.ps1`, `scripts/pose-video-coordinate-comparison.ps1`과 실험 문서에서 타임아웃, 부분 기록, 재개 설계를 확인한다. |
| 실험 원본·비교표 | 로컬 결과 루트의 `a51-model-comparison/{smoke,throughput}`과 [실험 비교표](../experiments/pose-model-comparison.md)를 사용한다. 공개본은 집계값만 사용하며 그래프는 비교 가능한 자료 확보 후 작성한다. |
| 의사결정·시연 | [기존 비교 ADR](../decisions/0002-pose-estimation.md)은 비교 범위 근거다. 최종 채택 ADR은 판단 대기다. 시연 후보는 상태 화면, 타임아웃 뒤 결과 보존, 프레임 지문 대조이며 촬영은 미실행이다. |

#### Checkpoint B/C · CameraX 검증 선택 및 준비

- **2026-12-13 20:49 KST · 개발자 결정** — MP4 비교에서 변환 P95가 전 조건 100ms를 넘었던 점을 근거로, 실제 사용 환경인 Galaxy A51 CameraX에서 변환과 SDK 비용을 분리하기로 했다. 영상 처리량의 강점이 있던 MediaPipe Lite GPU 요청과 필수 관절 가용률의 강점이 있던 ML Kit Base CPU 선호를 유지한다. 유효 검출 15 FPS와 전체 P95 100ms 목표도 유지한다. CameraX에서 변환이 주요 병목이면 모델 확정이나 목표 완화보다 앞서 변환 개선안을 검토한다. 개선 적용과 최종 후보 채택은 개발자 판단 대기다.
- **개발자 검증 조건** — 고정 구도에서 실제 사람이 참여하고 조명·거리·렌즈 방향·신체 위치를 통제한다. 정적 자세의 좌표 흔들림·연속 누락은 운동 중 결과와 분리한다. 시작 전에 작업 상태를 저장하고 준비 신호를 기다린다. 사진·영상·원시 좌표를 저장하지 않고 집계만 남긴다.
- **Codex 구현 및 검증 준비** — 실험 Debug의 기존 CameraX 측정에 한쪽 고관절·무릎·발목 조합의 가용, 보류, 연속 누락을 추가했다. 실제 프레임 전처리·SDK 정책은 기존과 같다. 역할과 측정 분모, 예상 소요, 중단 이후 재개 위치는 [작업 재개 체크포인트](../experiments/pose-model-comparison.md#camerax-실기기-작업-재개-체크포인트)에 기록한다. 정면 2조건은 60초씩 성공했고 측면은 순서를 교차해 진행한다.
- **오류와 수정** — ADB가 CameraX Activity를 찾지 못했다. Codex가 실험 Debug 소스셋의 매니페스트 대체를 확인하고 기존 CameraX 진입점과 권한·기능 선언을 복구했다. 실험 Debug 재빌드·JVM·재설치·실기기 실행 및 Release 매니페스트/자산 작업이 통과했다. 이 변경은 실험 Debug 매니페스트에 한정한다.
- **정면에서 확인한 결과** — A51 후면 640 × 480에서 각각 60초 측정했다. Lite GPU 요청은 7.85 FPS, 콜백→결과 P95 112ms, 필수 관절 보류 근사치 0%였다. Base CPU 선호는 9.80 FPS, P95 99ms, 보류 근사치 11.73%였다. MP4에서 관찰한 필수 관절 모델 간 양상이 같은 방향으로 반복되지 않았다. 복사보다 회전과 SDK 비용이 컸고 두 조건 모두 처리량 목표에 미달했다. 실제 표시 지연, 동작 중 정확도, 백엔드와 최종 모델은 별도 검증 또는 판단 대기다. [정면 실측](../experiments/pose-model-comparison.md#2026-12-13-camerax-정면-정지-자세--galaxy-a51)
- **측면 정지 검증 완료** — 두 회차 모두 정상 종료했고 모델 실행 순서를 정면과 교차했다. 양쪽 모두 필수 관절 조합 가용률 100%였다. Base CPU 선호는 10.15 FPS·P95 97ms, Lite GPU 요청은 8.05 FPS·P95 114ms였다. 두 회차 모두 열 상태 1→1이었다. SDK와 회전이 주요 계측 비용이었다. 정면과 측면의 관절 가용성 결과 차이는 추적 상태·구도 등 원인과 분리하지 못했다. 실제 운동·장시간과 최종 모델은 별도 검증 또는 개발자 판단 대기다. [측면 실측](../experiments/pose-model-comparison.md#2026-12-13-camerax-측면-정지-자세--galaxy-a51)
- **재개 가능 증빙** — 실험 앱의 CameraX 결과 네 건은 성공 상태와 시간 구간을 확인했다. 로컬 실험 문서에 집계와 순서를 정리했다. 원본 영상·사진·개인 식별 좌표를 기록하거나 외부에 전송하지 않았다. Release runtime classpath에는 MediaPipe·ML Kit 자세 SDK가 없었고 Release 매니페스트/자산 작업도 통과했다. 최종 모델 채택, 제품 목표 변경, 추가 최적화의 적용은 개발자 판단 대기다.
- **21:13 KST 운동 비교 완료** — 개발자가 짧은 측면 스쿼트를 추가로 승인하고 직접 움직였다. Codex가 모델 전환, 측정 버튼 자동화, 저장 결과 수집과 비교를 맡았다. Base CPU 선호는 10.03 FPS·어댑터 결과 P95 96ms·필수 관절 보류 근사치 4.59%, Lite GPU 요청은 8.33 FPS·107ms·11.81%였다. 정지 좌표 변동과 운동 중 좌표 이동을 분리했다. 준비 중 생긴 6.33초의 별도 수동 기록을 보존하고 계획 회차 비교에서 제외했다. 장시간 안정성과 제품 화면 지연은 미검증이다. [운동 실측 및 한계](../experiments/pose-model-comparison.md#2026-12-13-camerax-측면-스쿼트--짧은-수동-측정)

#### Checkpoint B/C · 반응성 병목 계측 우선

- **개발자 결정** — 2026-12-13 KST. 제품에서 반응성을 가장 중요하게 보기 때문에 장시간 안정성보다 15 FPS 미달 원인 규명을 우선한다. 15 FPS 이상·전체 P95 100ms 이하와 두 후보를 유지한다. 조건 변경이나 최적화 적용에 앞서 회전·변환, 프레임 게이트와 누락, SDK, 첫 표시 구간을 분리하고 A51 제약이 의심되면 Pixel 8 교차 검증도 검토한다. 최적화와 모델 선정은 개발자가 결정한다.
- **Codex 분석·구현** — 기존 CameraX 기록에서 SDK는 평균 약 62~64%, 회전은 약 30~31%였다. 기존 입력 규칙을 유지하며 같은 프레임의 센서→콜백(시간 기준 확인 시), 콜백→회전 완료, 첫 오버레이 그리기, 단일 추론 슬롯 점유를 계측했다. SDK만 남긴 처리율과 제거 가능한 비용의 추정치를 실측과 구분했다. [지표 정의, 이론적 한계 및 검토 후보](../experiments/pose-model-comparison.md#camerax-반응성-병목과-추가-계측)
- **재개 상태** — 브랜치 `experiment/pose-model-comparison`. 10조건 MP4와 CameraX 정지·운동 6회 기록을 보존했다. 추가 계측 실험 Debug와 운동모듈 JVM, Release 매니페스트·자산 작업을 완료했다. Galaxy A51 측면 계측에서 Base CPU 선호부터 실행했다. 모델과 최적화 적용 결정은 대기다.
- **구현 검증 중 오류** — 새 계측 이름을 UI에서 사용하면서 열거형 생성자에 이름 필드를 연결하지 않아 첫 Kotlin 빌드가 실패했다. Codex가 필드 선언을 추가하고 실험 Debug, 운동 모듈 JVM, Release 매니페스트·자산 작업을 재실행해 통과를 확인했다. 실기기 Base CPU 선호에서는 기존 콜백→결과 P95 97ms와 새 센서→첫 그리기 P95 212ms가 서로 다른 처리 경계를 보여 줬다. 원본 영상·이미지나 개별 관절 좌표는 기록하지 않았다.
- **21:33 KST · 추가 계측 완료** — 개발자가 두 측면 정지 회차에 직접 참여했고, Codex가 모델 전환·측정·집계 확인을 맡았다. 센서→첫 그리기 P95는 Lite GPU 요청 238ms, Base CPU 선호 212ms였다. 회전 제거의 제한적 효과, SDK 및 콜백 이전 처리 비용, 15 FPS와 제품 P95 100ms의 차이를 실측과 별도 산술 추정으로 기록했다. Lite의 좌측 필수 관절 가용률이 이전 동일 목적 측면 측정과 달랐던 결과를 보존했다. 일반 Debug·Wear OS·일반 및 실험 JVM·실험 Debug·Release 매니페스트/자산 작업이 통과했다. 동일 APK의 Pixel 8 교차 실험 권고, 실제 화면 표시·장시간·계측 오버헤드 미측정, 최적화·모델 확정의 개발자 판단 대기를 남겼다. [추가 계측 결과](../experiments/pose-model-comparison.md#추가-계측-실측-결과--2026-12-13-kst)

#### 가설 수정 · 앱 내부 지연과 카메라 경계 분리

- **개발자 결정** — 2026-12-13 KST. 동일한 후보와 유효 15 FPS·전체 P95 100ms 목표를 유지한다. CameraX 회전 평균 25~31ms와 모델 미제출률 65% 이상을 근거로 모델 변경이나 목표 완화 전에 앱 내부 구조를 확인하기로 했다. 기존 전처리와 추론 정책을 유지하고 계측과 대안 검토만 수행한다.
- **처음 가설 → 관측 → 수정** — MP4의 YUV 복사·변환 P95 162~180ms가 제품 지연에도 비슷한 병목일 가능성을 우선 검토했다. CameraX의 앱 Bitmap 복사 P95는 4~5ms였으며, 같은 비용은 앱 콜백 이후에 재현되지 않았다. CameraX는 RGBA 포맷을 콜백 전에 준비하고 센서→콜백 실측에는 변환 이외의 카메라·전달 비용도 섞인다. 콜백 이후의 회전, SDK와 단일 슬롯, 화면 반영을 각기 살피는 방향으로 가설을 수정했다. [CameraX ImageAnalysis](https://developer.android.com/media/camera/camerax/analyze)
- **Codex 구현** — 슬롯 반납→다음 획득, 전달 프레임 센서 시각 간격, 결과→첫 오버레이 그리기, 회전만 제거한 프레임별 점유 추정과 Perfetto 오버레이 표식을 추가했다. 실험 Debug 빌드·JVM과 A51 설치가 통과했다. 영상·이미지·개별 관절 좌표는 수집하지 않는다. 최적화와 모델 채택은 개발자 판단 대기다.
- **실기기 A/B와 재현** — 개발자는 같은 측면 정지 자세로 세 회차에 참여했다. Codex가 설치·설정 전환·측정·저장을 자동 처리했다. Base CPU 선호의 상세 계측 끔/켬에서 유효 FPS는 9.77/9.72, 콜백→결과 P95는 103/103ms였다. Thermal Status가 달라 순수 계측 오버헤드 확정은 보류했다. 앱 미제출은 세 회차 모두 슬롯 busy와 정확히 일치했고, 슬롯 반납→다음 획득 시간은 평균 14.93~20.26ms였다. 회전 제거 가정은 프레임별로 계산하고 실제 최적화로 해석하지 않았다. [실험과 대안](../experiments/pose-model-comparison.md#camerax-게이트-오버헤드-프레임-표시-경계-재검증)
- **표시 계측의 실패와 해결** — 표준 `android_frames`에서 앱 이름에 의존한 첫 조인은 표본 0건이었다. Codex가 실제 타임라인에서 앱 프로세스 이름 누락과 `Choreographer#doFrame` 토큰 보존을 확인했다. 오버레이 표식→vsync→앱 Surface→SurfaceFlinger 표시 토큰으로 연결해 같은 앱 레이어 67/68건에서 첫 그리기→표시 P95 60.22ms를 확인했다. 누락 표본을 채우거나 서로 다른 표본 집합의 P95를 합산하지 않았다. 작업 브랜치와 실험 기록에 재개 근거를 저장했다.
- **2026-12-14 PR 준비 재개** — ACP 연결 중단 후 개발자가 기존 코드·실측 원본을 보존한 채 비교 작업을 독립 PR로 정리하도록 승인했다. Codex는 기존 Debug·중복 클래스·JVM 검증 결과와 작업 트리를 대조하고, 개인 저장소의 기존 브랜치에서 공개 경로를 점검했다. 12월 13일 실험 Debug·중복 클래스·운동 모듈 JVM 성공 로그를 재확인했다. 12월 14일 `assembleRelease`와 `releaseRuntimeClasspath` 검사를 실행해 Release 빌드 성공 및 자세 실험 SDK 의존성 부재를 확인했다. 공개 기록은 집계로 유지한다. 회전 최적화와 최종 모델 채택은 별도 개발자 판단이다.

## Phase 3-C 개발자 모델 선정 · Phase 3-D 회전 경로 검증

- **개발자의 판단** — 2026-12-14 KST. Codex가 3-B-6에서 두 후보와 우선 회전 검증을 제안했다. 개발자가 반응성을 최우선, 관절 안정성을 그다음으로 두고 실제 측면 스쿼트의 FPS·지연·보류·누락 결과에 근거해 ML Kit Base CPU 선호를 선택했다. 정면 정지에서 Lite의 관절 가용성이 더 높았고 순차 카메라 실험이 동일 프레임을 공유하지 않았다는 한계를 반영했다. 기존 성능 목표를 유지하고 15 FPS 달성을 이번 최적화 검증의 종료 조건과 분리했다. [선정 ADR](../decisions/0003-pose-model-selection.md)
- **범위와 AI 제안** — 개발자는 첫 변수를 앱 회전으로 제한하고 프레임 인계·렌더링·교차 기기 등은 운동 기능 구현 이후 검토하기로 했다. Codex는 공식 ML Kit 입력 API를 확인하고 CameraX의 복사·게이트를 그대로 유지하는 회전 메타데이터 옵션을 제안·구현했다. SDK 회전으로 앱 픽셀 회전 비용이 줄 수 있으나 SDK 내부 변환으로 비용이 이동할 가능성을 별도 지표로 확인한다.
- **재개 및 증빙** — [이슈 #13](https://github.com/kimdoyeon1234/FitMate-Extended/issues/13), `perf/pose-camera-rotation`, 기준 `2bdd1b9`. GitHub 연동의 이슈 쓰기 권한이 부족해 개인 저장소 API에서 인증 정보를 노출하지 않고 생성했다. `copyUpright`와 `MlKitPoseDetector` 변경, `PoseFrameGeometryTest`, [회전 A/B 실험](../experiments/pose-camera-rotation.md)을 연결한다. 실험 Debug·운동 모듈 JVM 및 Release 매니페스트·자산 작업을 통과했다. 구현 당시 회전 경로 채택과 제품 연결은 미결정이었다.
- **2026-12-14 A/B 완료** — 개발자가 A51에서 잠금을 해제하고 두 측면 정지 회차를 같은 자세로 진행했다. Codex가 앞서 보류됐던 ADB 설치 상태를 확인하고 10초 워밍업·60초 자동 실행·집계 추출을 처리했다. SDK 회전 정보는 9.35→10.78 유효 FPS 및 103→96ms 콜백→결과 P95를 기록했지만 SDK 구간 평균은 54.01→71.48ms였다. 필수 관절 보류율은 0%→13.89%, 그 기준으로 본 유효 FPS는 9.35→9.30이었다. 예상과 달리 일반 유효 FPS 향상이 필수 관절 가용 처리량으로 이어지지 않았다. 기능 동등성은 아직 확보되지 않아 Codex는 기본 Bitmap 경로 유지를 권고하며, 개발자에게 판단 근거를 전달했다. [실측·실패 후보·재현 절차](../experiments/pose-camera-rotation.md#2026-12-14-galaxy-a51-실기기-ab)

## 2026-12-15 · Phase 3 종료 검토

- 개발자 요청 요약 — 반응성을 우선하되 실제 운동 판정에 쓸 수 있는 관절 확보량을 기준으로 회전 방식을 결정한다. 개발자는 기존 정적 계측에서 평균 24.68ms가 걸린 앱 회전을 직접 제어할 수 있어 먼저 검증하기로 했다.
- Codex 제안과 구현 — Bitmap 픽셀 회전 대신 같은 복사본과 각도를 ML Kit에 전달하면 앱의 회전 비용을 줄일 수 있다고 제안했다. 실험 Debug에 두 경로를 구현했다. 개발자가 해상도·슬롯·백프레셔·표시·검출 기준을 고정하고 측면 자세로 참여했으며 Codex가 계측과 집계 비교를 담당했다.
- 검증 — 유효 검출 FPS는 15.33% 증가했고 콜백→결과 P95는 6.80%, 센서→첫 그리기 P95는 3.65% 감소했다. 그러나 각도와 횟수 판정에 필요한 관절을 확보한 FPS는 9.35에서 9.30으로 0.53% 감소했다. 앱 회전을 생략한 조건에서 SDK 평균이 17.47ms 늘었다. SDK 내부로 일부 비용이 옮겨갔을 가능성은 있지만 세부 처리 시간은 측정하지 못했다. 서로 다른 실시간 입력을 한 번씩 측정해 관절 누락의 원인을 회전 방식으로 특정할 수 없다.
- 판단 순서 — Codex가 13.89%의 보류와 최대 1.76초 누락을 포함해 검토하고 Bitmap 유지를 먼저 권고했다. 개발자는 검출 횟수가 늘어도 각도 계산과 횟수 판정에 사용할 데이터가 늘지 않았다는 이유로 권고를 수용했다. 실험 결과를 제품 적용 성과로 계산하지 않는다.
- 유효 검출 15 FPS 이상과 전체 P95 100ms 이하 목표는 미달 상태로 유지한다. 콜백→결과 P95만으로 전체 지연을 판정하지 않는다. 운동 분석 구현 후 동일 입력에서 좌표·각도·필수 관절 동등성과 판정 가능한 FPS 개선이 재현되는지 확인한 뒤 재검토한다. 최신 프레임 인계, 표시 지연, 장시간 발열·안정성, Pixel 8 교차 검증 및 추가 모델 최적화는 후속 과제다.

[선정 및 유지 결정](../decisions/0003-pose-model-selection.md) · [측정표와 재현 조건](../experiments/pose-camera-rotation.md)
