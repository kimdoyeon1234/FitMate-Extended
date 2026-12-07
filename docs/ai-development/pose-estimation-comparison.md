# Phase 3-A 자세 인식 실험 개발 기록

- 날짜: 2026-12-03
- 기준: 개인 저장소 `main`의 `6743f5a`. CameraX PR #3 병합 커밋 `485d3c9`를 포함한다.
- 작업 브랜치: `experiment/pose-estimation`
- 승인 범위: 실시간 기본 인식, 모델 두 가지, 기본 성능 지표, 개발 규칙 및 로드맵 정리
- 실험 설계와 실기기 재현 방법: [실시간 자세 인식](../experiments/pose-estimation-comparison.md)
- 기술 선택 상태: [검토 중](../decisions/0002-pose-estimation.md)

## 기여와 검토

개발자가 제품 범위, 버전, Git 작업 순서와 검증 조건을 승인하고 Debug 화면 참고 이미지를 제공했다. Codex가 기존 CameraX 생명주기를 조사하고, 변형 격리·모델 자산 검증·두 SDK 어댑터·오버레이·통계를 구현하고, JVM 테스트와 문서를 작성했다. 실기기에서 개발자가 직접 확인하는 항목은 실험 문서의 절차에 기록했다.

## 검증 결과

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
