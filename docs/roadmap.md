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
| Phase 4-A · 스쿼트 기준 설계 | 설계 승인 완료 · 구현 전 | [근거와 판정 설계](experiments/squat-analysis-design.md) · [협업 기록](ai-development/squat-analysis-design.md) |
| Phase 4-B · 실루엣 가이드 | 미착수 | 위치·방향·전신 여백, 모호한 측 선택과 준비 흐름 |
| Phase 4-C · 관절 각도와 안정화 | 미착수 | 직립 보정·실측 유효성·추적 복구. B+C 이후 실기기 1차 |
| Phase 4-D · 자동 반복 집계 | 미착수 | 시간 기반 상태 전이·중복 방지·수동 전환 경계 |
| Phase 4-E · 실시간 피드백 | 미착수 | 진행·횟수·인식 상태, 무음·효과음·음성. D+E 이후 실기기 2차 |
| Phase 4-F · 성능 검증 | 미착수 | 가능한 항목은 2차와 병행. [연결 전·통합 검증 체크리스트](experiments/squat-analysis-design.md#단계별-검증-체크리스트) |
| Phase 5 · 수행 화면과 자세 피드백 | 개발 예정 | 수동 세트 흐름 검증과 낮은 신뢰도에서의 판정 보류. 세트별 실제 횟수는 기존 서버 계약을 유지하는 Room 로컬 저장안과 서버 API 확장안을 비교 |
| Phase 6 · 확장 검토 | 개발 예정 | 측정 결과로 종목 확대와 저장 필요성 판단. 서버 변경 시 워치 호환성 검증 |
