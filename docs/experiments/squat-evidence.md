# 맨몸 스쿼트 근거 비교 · Phase 4-A

2026-12-15 KST 조사. [승인된 판정 설계](squat-analysis-design.md)에서 사용하는 연구 ID다. 아래 결과의 모집단·분모·모델이 다르므로 연구 간 성능 순위를 매길 수 없다. FitMate에서 새로 측정한 값은 없다.

## 원문과 확인 범위

- **S1** Savini D, Sellitto G, Molinari MR, Cafiero D, Conciatori L, Tamburlani M, Gigli L, Ruotolo I, Galeoto G, Servadio A (2026). [Feasibility and Usability of Smartphone-Based Markerless Motion Analysis for Remote Monitoring of Lower-Limb Rehabilitation Exercises in Patients with Musculoskeletal Disorders: A Prospective Pilot Study with Implications for Sports Rehabilitation](https://www.mdpi.com/2306-5354/13/12/1519). Bioengineering 13(12), 1519. DOI 10.3390/bioengineering13121519. Table 1, Figures 1–3, §2.4 Positioning and calibration, §4.3–4.4, Table A2.
- **S2** Wade L, Needham L, Evans M, McGuigan P, Colyer S, Cosker D 외 (2023). [Examination of 2D frontal and sagittal markerless motion capture: Implications for markerless applications](https://journals.plos.org/plosone/article?id=10.1371/journal.pone.0293917). PLOS ONE 18(11), e0293917. DOI 10.1371/journal.pone.0293917. [PMC10635560](https://pmc.ncbi.nlm.nih.gov/articles/PMC10635560/)과 동일한 출판사 원문, Methods, Fig 1, Results.
- **S3** Ota M, Tateuchi H, Hashiguchi T, Kato T, Ogino Y, Yamagata M, Ichihashi N (2020). [Verification of reliability and validity of motion analysis systems during bilateral squat using human pose tracking algorithm](https://doi.org/10.1016/j.gaitpost.2020.05.027). Gait & Posture 80, 62–67. DOI 10.1016/j.gaitpost.2020.05.027. [PubMed 초록](https://pubmed.ncbi.nlm.nih.gov/32485426/) 범위만 인용.
- **S4** Oliosi E, Ferreira S, Giordano AP, Viveiros G, Parraca J, Pereira P, Guede-Fernández F, Azevedo S (2026). [Evaluation of Smartphone Camera Positioning on Artificial Intelligence Pose Estimation Accuracy for Exercise Detection: Observational Study](https://mhealth.jmir.org/2026/1/e82412). JMIR mHealth and uHealth 14, e82412. DOI 10.2196/82412. Methods의 Pipeline Implementation 및 Results.
- **S5** Demers E, Pendenza J, Radevich V, Preuss R (2018). [The Effect of Stance Width and Anthropometrics on Joint Range of Motion in the Lower Extremities during a Back Squat](https://intjexersci.com/ijes/vol11/iss1/9). International Journal of Exercise Science. DOI 10.70252/BWZE8275. [초록](https://pubmed.ncbi.nlm.nih.gov/29997725/) 범위.

## 연구에서 한 일과 적용 범위

| 연구 | 대상·입력·기술 | 측정 및 판정 | 보고 결과와 한계 | FitMate 적용 제안 |
|---|---|---|---|---|
| S1 | 하지 근골격계 질환 성인 34명, 감독 환경 1주 3세션, 스마트폰 후면 MediaPipe BlazePose | 측면 부분 스쿼트의 고관절–무릎–발목 내각이 개인 기준 아래로 내려가는지 검사. 뒤꿈치–발끝 높이 차, 귀–어깨 거리와 고관절–어깨–귀 각도는 피드백 | 유지·참여율 각 100%. 각도 정확도와 집계 오차를 검증한 연구가 아니다. 추적 실패 빈도도 미확인 | 횟수와 보조 피드백 분리, 초기 위치 확인 |
| S2 | 건강인 15명 지면 보행. 정면·측면 영상 각각 OpenPose 25점, 마커 카메라 15대와 대조 | 고관절·무릎·발목 투영각 일치도 분석. 반복 판정 없음 | 측면에서 가려진 고관절·무릎의 편향 표준편차 및 일치한계가 보이는 쪽의 약 두 배. 보행 결과를 스쿼트 오차 배수로 전용할 수 없음 | 가까운 쪽을 우선 검증하고 먼 쪽과 별도 집계 |
| S3 | 건강한 청년 20명 양발 스쿼트, 오른쪽 디지털 카메라 OpenPose와 동시 VICON | 몸통·고관절·무릎·발목 각도의 반복 신뢰도와 장비 간 일치도. 횟수 기준 없음 | 장비 간 ICC는 몸통·무릎·발목이 상당하거나 거의 완전, 고관절은 fair. 고정 편향도 관찰. ML Kit로의 전이 미검증 | 무릎 중심 신호, 고관절은 별도 검증 |
| S4 | 건강한 대학생 44명 중 스쿼트 22명, 팔굽혀펴기 22명. 스마트폰 12개 구도. 2D 17점, 모바일 MoveNet과 클라우드 EvoPose2D 설명 | 프레임별 상태 분류와 마르코프 기반 집계. 개별 무릎 각도 컷오프는 확인되지 않음 | 스쿼트 사선 200cm에서 검출률 95.5%, 횟수 MAE 0.05회. 측면 90cm는 0%, MAE 5회. 영상별 횟수 지표이며 관절 검출률과 다름. 거리와 방향 모두 고려 필요 | 사선을 비교 후보로 남긴다. 측면 각도 기준을 사선에 복사하지 않는다 |
| S5 | 건강한 청년 32명, 골반 폭 기준 세 가지 발 간격의 무부하 백 스쿼트. 천골·우세측 대퇴·하퇴·발 전자기 센서, 카메라 없음 | 허벅지 방향 10° 간격에서 고관절·무릎 굴곡과 발목 배측굴곡 비교. 반복 판정 없음 | 좁은 간격에서 각도가 커지는 경향, 특히 발목에서 뚜렷. 단일 신체 비율로 적정 깊이를 정할 근거는 없음 | 발 간격과 자세를 보정 전후 유지하고 개인 범위 차이를 검증 |

## 직접 적용하기 어려운 부분

- S1 Table 1에서 같은 측면이라도 브리지는 고관절 신전, 레그컬은 무릎 각도, 뒤 런지는 무릎과 반대 발목의 높이 차, 카프 레이즈는 발목–발끝 높이 차를 활용한다. 다른 종목의 기준을 스쿼트에 합치지 않는다.
- S1 Fig 2의 서기 과제는 바닥 거치대, 세로 화면, 거리 2.5m(지침 2–3m), 광축 상향 20°였다. Table A2의 중간 스쿼트 무릎 투영 오차 −3.2°는 해당 기하 모형의 추정치다. 실측 보정 상수가 아니다.
- S1은 프레임 안에 위치한 후 시범·음성에 따라 개인 가동 범위를 보정했다. §4.3은 조명, 프레임 이탈, 가림, 좌우 뒤바뀜을 논한다. 오류 수정 사용성 점수를 추적 실패만으로 설명하지 않는다. 문헌에서 FitMate의 실루엣 재표시 정책을 검증한 바 없다.
- S2의 양방향 칼만 평활은 미래 표본을 쓴다. 실시간에서는 과거 표본만 쓰는 필터의 지연과 최저점 감쇠를 별도로 검증해야 한다.
- Google [PoseLandmark](https://developers.google.com/android/reference/com/google/mlkit/vision/pose/PoseLandmark), [Pose Detection](https://developers.google.com/ml-kit/vision/pose-detection), [분류와 반복 예시](https://developers.google.com/ml-kit/vision/pose-detection/classifying-poses). 33점의 InFrameLikelihood는 이미지 안에 있을 가능성이다. 가림 여부나 위치 정확도를 보장하지 않는다. Google의 하강 클래스 진입·이탈 예시는 분류 확률을 사용한다. 아래 설계의 각도 이력과 시간 규칙은 FitMate 제안이다.

## Phase 4-A 근거의 사용 범위 · 2026-12-15

| 직접 확인한 범위 | FitMate 결정 및 추가 검증 |
|---|---|
| S1의 프레이밍·개인 보정, 추적 오류 가능성 | 개발자가 먼저 제안한 실루엣을 위치 안내로 채택. 체형 일치 판정과 시범 스쿼트 의무화는 제외. 재정렬 시점은 자체 시험 대상 |
| S2의 보행 가림 차이, S3의 측면 스쿼트 각도 일치도, S4의 사선 집계 결과 | 측면 고정·동일 측 세 점 선택. 자동으로 가까운 측을 정확히 고른다는 근거는 없으므로 사용자 확인 측과 비교 예정 |
| S5의 발 간격 차이와 Google의 상태 진입·이탈 예시 | 직립 자동 보정과 이력 기반 집계를 설계했다. 60°·100ms·600ms, 1초 및 5표본·3초 준비, 250ms 복구와 1초 재안내는 FitMate의 미검증 설정이다 |

[최종 설계 및 검증 계획](squat-analysis-design.md) · [제안과 개발자 판단의 순서](../ai-development/squat-analysis-design.md)
