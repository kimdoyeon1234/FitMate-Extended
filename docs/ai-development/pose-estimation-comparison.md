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
