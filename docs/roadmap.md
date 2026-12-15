# 개발 로드맵

| 단계 | 상태 | 완료 기준 |
| --- | --- | --- |
| Phase 0 · 개발 환경 | Debug 빌드 검증 완료 | JDK·원격 확인, 휴대폰·워치 APK 생성. 상세 범위는 [환경 검증 기록](ai-development/phase-0-environment-verification.md) 참고 |
| Phase 1 · AI 개발 환경 | 문서 작성 및 검토 | 작업 규칙, README, 이슈·PR 템플릿과 기록 구조 준비 |
| Phase 2 · Debug 카메라 입력 | 구현 및 카메라 태스크 재검증 완료 | CameraX 프리뷰·프레임 수신 및 독립 런처. [검증 기록](ai-development/debug-camera-input.md) |
| Phase 3-A · 기본 자세 인식 | Debug·JVM 검증 완료, 실기기 예비 인식 확인 | MediaPipe Lite·ML Kit Base, 실시간 오버레이 및 기본 지표. 두 SDK 초기화·관절 인식 확인. 동일 조건 비교와 나머지 회귀 검증 대기. [검증 절차](experiments/pose-estimation-comparison.md) |
| Phase 3-B · 모델 비교 | 비교 종료 | [5개 모델과 CameraX 검증](experiments/pose-model-comparison.md) |
| Phase 3-C · 선정 | 결정 완료 | [ML Kit Base CPU 선호](decisions/0003-pose-model-selection.md) |
| Phase 3-D · 회전 실험 | 2026-12-15 종료 | [Bitmap 유지](experiments/pose-camera-rotation.md). SDK 경로는 실험용. 성능 목표 미달, 운동 분석 구현 후 재검증 |
| Phase 4-A · 스쿼트 기준 설계 | 미착수 | 재개 시 논문에서 필수 관절·촬영 방향·관절 각도·판정 기준을 확인하고 서비스 제안과 구분 |
| Phase 4 · 관절 각도와 반복 | 개발 예정 | 각도·반복 판정 JVM 테스트 및 실기기 검증 |
| Phase 5 · 수행 화면과 자세 피드백 | 개발 예정 | 수동 세트 흐름과 함께 검증하고, 낮은 신뢰도에서 판정 보류 |
| Phase 6 · 확장 검토 | 개발 예정 | 측정 결과로 종목 확대와 저장 필요성 판단. 서버 변경 시 워치 호환성 검증 |
