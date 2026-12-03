# Phase 3-B-3 실기기 벤치마크 데이터 수집

## 실행과 통제

실험 Debug APK는 `./gradlew.bat :app:assembleDebug -PposeExperiment=true`로 빌드한다. 실기기에서 FitMate 카메라 테스트를 열어 카메라와 실행 조건을 고른 후 **벤치마크 시작 (5회)** 을 누른다. 조건은 MediaPipe Lite CPU·GPU, ML Kit Base CPU·CPU_GPU다. 카메라만 조건은 별도로 실행한다. GPU 초기화 실패 화면에서도 벤치마크 버튼으로 시도와 사유를 실패 기록에 남길 수 있다. 앱은 CPU를 자동으로 선택하지 않는다.

반복마다 버튼을 누른 시점 또는 직전 반복이 끝난 뒤의 새 정상 SDK 반환을 최대 15초 기다린다. 빈 포즈도 SDK 정상 반환이며 검출 성공은 별도 지표다. 카메라만 조건은 새 분석 콜백을 사용한다. 해당 결과 시각부터 10초 워밍업한 뒤 새 집계로 60초간 측정한다. 같은 조건의 다섯 반복은 엔진을 재사용한다. 초기화와 첫 정상 반환 시간은 세션 최초 값이다. 모델·가속·렌즈 전환, 화면 이탈 또는 수동 중단으로 실행이 끊기면 현재 반복의 상태와 가능한 부분 통계를 보존한다. 입력 해상도가 측정 도중 바뀌면 중단으로 처리한다.

동일 기기·실제 해상도·렌즈·방향·조명·거리·동작 순서를 고정한다. 좌표 안정성 비교에는 정지 자세를 사용하고 구간을 별도 기록한다. 다섯 반복의 조건 묶음을 실행할 때 기기 간 또는 재실행 간 순서를 교차한다. 예를 들어 첫 묶음은 MediaPipe CPU → MediaPipe GPU → ML Kit CPU → ML Kit CPU_GPU, 다음 묶음은 역순으로 한다. 카메라 기준선은 전후에 실행한다. 열 상태·실내 환경과 상세 계측 설정을 기록하고 비교 조건끼리 일치시킨다.

## 지표 정의

| JSON 지표 | 단위와 측정 범위 |
| --- | --- |
| `received_fps`, `completed_fps`, `valid_fps` | 분석 콜백, 정상 SDK 반환, 유효 랜드마크 한 개 이상인 반환 건수를 측정 경과 초로 나눈 평균 FPS |
| `received_frames`, `submitted_frames`, `completed_frames` | 분석 콜백, 살아 있는 세션에서 모델 워커가 실행한 건수, 마감 전 정상 반환 건수. 카메라만에서는 제출이 해당 없음 |
| `busy_drop_percent` | 처리 중 건너뛴 콜백 ÷ 수신 콜백 × 100. CameraX가 분석 콜백 전에 폐기한 프레임은 미관측 |
| `not_submitted_percent`, `uncompleted_after_callback_frames` | 콜백 이후 미제출률과 미완료 건수. 준비 전·실패·종료 경계의 진행 중 작업이 포함될 수 있어 센서 프레임 드롭률과 구분 |
| `sdk_latency` | MediaPipe VIDEO 호출, 또는 ML Kit process 제출부터 Task 정상 반환 관측까지의 ms. Bitmap 변환과 랜드마크 매핑 제외. Mean은 나노초 합, P50은 중앙값, P95·P99는 nearest-rank를 1 ms 하한 버킷으로 집계 |
| `callback_to_result_latency`, `phase_latency` | 기존 콜백→어댑터 반환과 단계별 ms. 10초 이상 표본은 분위수의 상한 버킷으로 집계. 카메라 콜백 이전 RGBA 변환과 실제 디스플레이 표시 미계측 |
| `process_cpu_one_core_percent`, `process_cpu_window_ms` | 앱 프로세스 CPU 시간 증가 / 실제 CPU 표본 간 단조 시계 경과 시간 × 100. 한 코어를 100%로 표기하며 멀티코어 사용으로 100% 초과 가능. GPU 사용률과 전 시스템 CPU 미계측 |
| `pss_start_kib`, `pss_end_kib` | 측정 전후 Android가 반환한 현재 프로세스 PSS(KiB). 정해진 시점 표본이며 최댓값이나 GPU 전용 메모리를 나타내지 않음. 중단 시 끝 표본은 비어 있을 수 있음 |
| `thermal_status_start`, `thermal_status_end` | API 29 이상에서 Android 시스템의 Thermal Status 정수(0 없음, 1 약함, 2 보통, 3 심함, 4 위험, 5 비상, 6 종료). API 28은 미확인 |
| `initialization_ms`, `first_result_ms` | 엔진 생성과 첫 정상 어댑터 반환까지의 각각의 세션 최초 소요 ms. ML Kit 생성 시간은 내부 가속 준비 완료 시간과 구분 |
| `joint_rms_percent_of_image_diagonal`, `joint_pairs` | 연속 정상 결과의 동일 ID·유효 관절 쌍에서 2D 변위 / 분석 이미지 대각선의 RMS와 해당 쌍 수. 관절 결측·해상도 변경 경계는 제외. 움직임이 있으면 실제 동작도 포함되며 기준 각도·좌표 대비 정확도는 측정하지 않음 |

CPU·PSS·열 상태는 반복의 경계에서만 읽는다. PSS는 측정 밖에서 수집하며 CPU 표본 간 실제 경과 시간은 별도로 남긴다. 원본 영상, 개별 좌표, 프레임 타임스탬프는 결과 파일에 포함하지 않는다. 지연 통계는 고정 크기 버킷, 안정성은 관절 33개의 이전 좌표와 누적값을 사용한다. 지원되지 않거나 관측하지 못한 지표는 JSON의 null로 기록한다.

## JSON 추출 및 상태

**JSON 내보내기**에서 Android 시스템 파일 선택기로 저장 위치를 고른다. 파일은 `schema_version`과 `runs` 배열을 포함한다. 각 반복에는 기기·Android·앱 버전, UTC 일시, 비교 묶음 및 실험 ID, 반복 회차, 모드, 요청 가속, 실제 백엔드 확인 상태, 실제 해상도·렌즈, 워밍업 및 측정 정보, 상태와 사유가 포함된다. Phase 3-B-2 자세 API는 실제 연산 백엔드를 조회하지 않으므로 자세 조건은 `unverified`로 저장한다. ML Kit CPU_GPU는 선호 요청이다.

각 반복의 진행 표식과 종료 집계를 앱 내부에 저장한다. 프로세스가 종료되기 전에 최종 저장하지 못한 진행 표식은 다음 내보내기에서 중단으로 변환한다. 결과 보존에 필요한 쓰기는 반복 시작과 종료 경계에만 발생한다. 실측을 진행하기 전에는 결과나 개선율을 기록하지 않는다.

[Android 프로세스 CPU 시간](https://developer.android.com/reference/android/os/Process#getElapsedCpuTime()) · [Thermal Status](https://developer.android.com/reference/android/os/PowerManager#getCurrentThermalStatus())
