# 0002. Debug에서 두 자세 인식 SDK 비교

- 날짜: 2026-12-03
- 상태: 검토 중
- 관련 실험: [실시간 자세 인식](../experiments/pose-estimation-comparison.md)

Phase 3-A는 CameraX 1.6.2 입력 위에 MediaPipe Lite와 ML Kit Base를 연결한다. 실험은 `:presentation:workout`의 독립 Debug 카메라 런처를 사용한다. 별도 모듈은 모델 실행을 공유할 때 다시 검토한다. SDK 호출과 좌표 변환은 Android 실험 소스에 둔다.

MediaPipe `tasks-vision:0.10.35`는 현재 Kotlin 2.0.21에서 검증할 후보이며, 최신 1.2.3은 전이 LiteRT-LM이 Kotlin 2.3 이상을 요구한다. ML Kit `pose-detection:18.0.0-beta5`는 공식 Android 가이드의 Base SDK다. 실험 Debug에만 최소 API 28을 적용한다. 두 모델에 같은 회전 보정 Bitmap을 입력하며 MediaPipe VIDEO는 직렬 작업 스레드에서 실행하고 ML Kit STREAM의 Task 완료를 같은 작업 스레드에서 기다린다.

MediaPipe의 world 좌표와 visibility·presence 및 ML Kit의 상대 깊이와 in-frame likelihood를 각각 보존한다. 모델별 0.5 기준과 이미지 경계를 적용한 점은 초기 표시와 검출 집계에만 사용한다. 원본 카메라 이미지는 메모리에서 처리한다.

양쪽 엔진의 실제 실기기 동작을 확인하고 Phase 3-B에서 전체 비교 환경을 만든 뒤 Phase 3-C의 결과로 채택 여부를 결정한다.

[MediaPipe Android 요구 사항](https://developers.google.com/edge/mediapipe/solutions/setup_android) · [ML Kit Android 가이드](https://developers.google.com/ml-kit/vision/pose-detection/android)
