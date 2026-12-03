# FitMate-Extended

<p align="center">
  <img src="images/fitmate-extended-banner.svg" alt="FitMate-Extended — AI-Powered Personal Fitness Assistant" width="1120" />
</p>

<p align="center">
  <strong>AI가 설계하고, 카메라가 분석하는 나만의 운동 루틴</strong><br />
  Android · Wear OS · Computer Vision
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&amp;logo=kotlin&amp;logoColor=white" />
  <img alt="Android" src="https://img.shields.io/badge/Android-147D54?style=for-the-badge&amp;logo=android&amp;logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-075CB4?style=for-the-badge&amp;logo=jetpackcompose&amp;logoColor=white" />
  <img alt="CameraX" src="https://img.shields.io/badge/CameraX-0067C3?style=for-the-badge&amp;logo=android&amp;logoColor=white" />
  <br />
  <img alt="Wear OS" src="https://img.shields.io/badge/Wear%20OS-185ABC?style=for-the-badge&amp;logo=wearos&amp;logoColor=white" />
  <img alt="ChatGPT" src="https://img.shields.io/badge/ChatGPT-11735A?style=for-the-badge" />
  <img alt="Codex" src="https://img.shields.io/badge/Codex-303646?style=for-the-badge" />
</p>

<p align="center">
  <a href="#key-features">주요 기능</a> ·
  <a href="#feature-preview">실기기 시연</a> ·
  <a href="#tech-stack">기술 스택</a> ·
  <a href="#architecture">아키텍처</a><br />
  <a href="#ai-assisted-development">AI 협업</a> ·
  <a href="#development-roadmap">로드맵</a> ·
  <a href="#getting-started">실행 방법</a>
</p>

## About Project

FitMate-Extended는 개인에게 맞춘 운동 계획을 실제 운동 수행과 연결하는 Android 프로젝트입니다. 장기적으로는 휴대폰 카메라로 움직임을 읽고, 각도·반복 수·자세 피드백을 운동 세션에 연결하는 것을 목표로 합니다.

| 구분 | 기여 범위 |
| --- | --- |
| **팀 프로젝트 · FitMate** | AI 기반 맞춤 루틴 추천, 운동 수행·기록, Wear OS 심박 및 운동 데이터 연동을 구현했습니다. |
| **개인 확장 · FitMate-Extended** | Debug 전용 CameraX 입력과 프레임 진단을 구현하고 실기기에서 검증했습니다. 카메라 화면은 로그인과 운동 세션 없이 독립 실행되며, 권한·Activity·의존성은 Debug에만 포함됩니다. |

## Key Features

![완료 · Debug 전용](https://img.shields.io/badge/%EC%99%84%EB%A3%8C-Debug%20%EC%A0%84%EC%9A%A9-1B7049?style=flat-square) ![개발 중](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%A4%91-075CB4?style=flat-square) ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square)

| 기능 | 상태 | 현재 범위 |
| --- | --- | --- |
| 실시간 카메라 입력 | ![완료 · Debug 전용](https://img.shields.io/badge/%EC%99%84%EB%A3%8C-Debug%20%EC%A0%84%EC%9A%A9-1B7049?style=flat-square) | 프리뷰, 권한 요청, 전·후면 전환 및 생명주기 관리 |
| 프레임 수집 및 성능 측정 | ![완료 · Debug 전용](https://img.shields.io/badge/%EC%99%84%EB%A3%8C-Debug%20%EC%A0%84%EC%9A%A9-1B7049?style=flat-square) | ImageAnalysis 콜백 기반 해상도·회전·수신 FPS·누적 수 표시 |
| AI 기반 신체 관절 인식 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | MediaPipe와 ML Kit 후보를 비교하고 랜드마크 추적을 검증 |
| 관절 각도 분석 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 지원 동작의 관절 각도 계산 |
| 운동 횟수 자동 측정 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 동작 단계 전이를 이용한 반복 판정 |
| 실시간 자세 교정 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 추적 신뢰도와 동작 조건에 따른 안내 |
| 기존 운동 수행 기능 통합 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 기존 휴대폰 운동 세션에 카메라 모드를 선택 기능으로 연결 |

카메라 입력과 프레임 진단은 [CameraX PR #3](https://github.com/kimdoyeon1234/FitMate-Extended/pull/3)에 포함되었습니다. 기능 상태는 [개발 로드맵](#development-roadmap)에서 단계별로 확인할 수 있습니다.

## Feature Preview

<p align="center">
  <img src="https://github.com/user-attachments/assets/34eb12dc-c991-4f7f-b377-59eedce156a5" width="270" alt="FitMate 카메라 테스트의 실기기 화면. 카메라 프리뷰와 프레임 해상도, 회전, 수신 FPS, 누적 수가 표시됩니다." />
</p>

**최초 실기기 관찰값**

| 프레임 해상도 | 회전 메타데이터 | 분석 콜백 수신 FPS | 측정 시점 누적 |
| :---: | :---: | :---: | :---: |
| 640 × 480 | 90° | 28.1 | 346프레임 |

표의 수치와 첨부 스크린샷은 **서로 다른 시점**에 기록했습니다. 28.1 FPS는 최초 테스트 중 한 시점의 분석 콜백 수신 속도입니다. 기기 모델명과 OS는 미확인입니다. 프레임은 진단에 사용한 뒤 해제하며 원본 영상은 저장하거나 전송하지 않습니다. [실기기 검증 기록](docs/experiments/pixel8-camera-input.md)

## Tech Stack

| 카테고리 | 기술 |
| --- | --- |
| **Language** | ![Kotlin · 2.0.21](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white) |
| **UI & Design** | ![Jetpack Compose · BOM 2024.09.00](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.09.00-075CB4?style=flat-square&logo=jetpackcompose&logoColor=white) ![Material 3](https://img.shields.io/badge/Material%203-4338CA?style=flat-square) ![FitMate · Design System](https://img.shields.io/badge/FitMate-Design%20System-075CB4?style=flat-square) |
| **Architecture** | ![Clean Architecture](https://img.shields.io/badge/Clean%20Architecture-475569?style=flat-square) ![MVVM](https://img.shields.io/badge/MVVM-4338CA?style=flat-square) ![Multi-Module · 12 modules](https://img.shields.io/badge/Multi--Module-12%20modules-075CB4?style=flat-square) ![Navigation Compose · 2.9.5](https://img.shields.io/badge/Navigation%20Compose-2.9.5-075CB4?style=flat-square) |
| **Dependency Injection** | ![Hilt · 2.57.1](https://img.shields.io/badge/Hilt-2.57.1-1B7049?style=flat-square&logo=android&logoColor=white) ![KSP · 2.0.21-1.0.28](https://img.shields.io/badge/KSP-2.0.21--1.0.28-7044CC?style=flat-square&logo=kotlin&logoColor=white) |
| **Asynchronous Programming** | ![Kotlin Coroutines · 1.9.0](https://img.shields.io/badge/Kotlin%20Coroutines-1.9.0-7044CC?style=flat-square&logo=kotlin&logoColor=white) ![Flow](https://img.shields.io/badge/Flow-7044CC?style=flat-square) |
| **State Management** | ![Lifecycle · 2.9.4](https://img.shields.io/badge/Lifecycle-2.9.4-1B7049?style=flat-square&logo=android&logoColor=white) ![ViewModel](https://img.shields.io/badge/ViewModel-075CB4?style=flat-square) ![StateFlow](https://img.shields.io/badge/StateFlow-7044CC?style=flat-square) |
| **Network & Authentication** | ![Retrofit · 2.11.0](https://img.shields.io/badge/Retrofit-2.11.0-1B7049?style=flat-square) ![OkHttp · 4.12.0](https://img.shields.io/badge/OkHttp-4.12.0-475569?style=flat-square) ![Kotlinx Serialization · 1.7.3](https://img.shields.io/badge/Kotlinx%20Serialization-1.7.3-7044CC?style=flat-square) ![Bearer Token](https://img.shields.io/badge/Bearer%20Token-475569?style=flat-square) |
| **Camera & Computer Vision** | ![CameraX · 1.6.2 · Debug](https://img.shields.io/badge/CameraX-1.6.2%20%C2%B7%20Debug-075CB4?style=flat-square&logo=android&logoColor=white) ![ImageAnalysis](https://img.shields.io/badge/ImageAnalysis-075CB4?style=flat-square) ![MediaPipe · 후보](https://img.shields.io/badge/MediaPipe-%ED%9B%84%EB%B3%B4-7044CC?style=flat-square) ![ML Kit · 후보](https://img.shields.io/badge/ML%20Kit-%ED%9B%84%EB%B3%B4-7044CC?style=flat-square) |
| **Wear OS** | ![Wear OS](https://img.shields.io/badge/Wear%20OS-075CB4?style=flat-square&logo=wearos&logoColor=white) ![Health Services · 1.1.0](https://img.shields.io/badge/Health%20Services-1.1.0-1B7049?style=flat-square) ![Wearable Data Layer · 18.2.0](https://img.shields.io/badge/Wearable%20Data%20Layer-18.2.0-075CB4?style=flat-square) ![Room · 2.6.1](https://img.shields.io/badge/Room-2.6.1-475569?style=flat-square) |
| **Build & Development** | ![Gradle · 8.13](https://img.shields.io/badge/Gradle-8.13-02303A?style=flat-square&logo=gradle&logoColor=white) ![AGP · 8.13.2](https://img.shields.io/badge/AGP-8.13.2-1B7049?style=flat-square&logo=android&logoColor=white) ![JDK · 21](https://img.shields.io/badge/JDK-21-475569?style=flat-square) ![Android SDK · 36](https://img.shields.io/badge/Android%20SDK-36-1B7049?style=flat-square&logo=android&logoColor=white) ![Android Studio](https://img.shields.io/badge/Android%20Studio-1B7049?style=flat-square&logo=androidstudio&logoColor=white) |
| **Testing** | ![JUnit · 4.13.2](https://img.shields.io/badge/JUnit-4.13.2-1B7049?style=flat-square) ![Espresso · 3.7.0](https://img.shields.io/badge/Espresso-3.7.0-475569?style=flat-square) ![Compose UI Test](https://img.shields.io/badge/Compose%20UI%20Test-075CB4?style=flat-square&logo=jetpackcompose&logoColor=white) |
| **AI-Assisted Development** | ![ChatGPT](https://img.shields.io/badge/ChatGPT-1B7049?style=flat-square) ![Codex](https://img.shields.io/badge/Codex-303646?style=flat-square) ![GitHub](https://img.shields.io/badge/GitHub-475569?style=flat-square&logo=github&logoColor=white) |

<details>
<summary>버전 기준과 Debug 의존성 상세</summary>

표의 라이브러리 버전은 [Version Catalog](gradle/libs.versions.toml), Gradle 버전은 [Gradle Wrapper](gradle/wrapper/gradle-wrapper.properties) 기준입니다. **Hilt 선언은 2.57.1**입니다. CameraX 도입 후 해석된 **휴대폰 Debug의 Dagger 런타임은 2.59**, Release의 Dagger 런타임은 2.57.1이었습니다. [의존성 검증 기록](docs/ai-development/debug-camera-input.md)

</details>

## Architecture

기존 Clean Architecture, MVVM, 멀티 모듈 경계를 유지합니다. 휴대폰의 기능별 Compose 화면과 ViewModel은 도메인 계약을 사용하고, 데이터 모듈이 Repository 구현과 외부 통신을 담당합니다.

<p align="center">
  <img src="images/frontend-architecture.svg" alt="팀 FitMate의 휴대폰 앱 아키텍처. 앱, 프레젠테이션, 데이터, 도메인 및 백엔드의 관계" width="780" />
  <br />
  <sub>팀 FitMate의 휴대폰 앱 아키텍처</sub>
</p>

| 영역 | Gradle 모듈 |
| --- | --- |
| 앱 | `:app`, `:wear` |
| 도메인과 데이터 | `:domain`, `:data` |
| 기능 UI | `:presentation:auth`, `:presentation:home`, `:presentation:routine`, `:presentation:workout`, `:presentation:record`, `:presentation:mypage` |
| 공통 UI와 통신 계약 | `:presentation:designsystem`, `:wearprotocol` |

```mermaid
flowchart TB
  PHONE["휴대폰 앱 · :app"] --> WORKOUT["운동 기능 · :presentation:workout"]
  WORKOUT --> DEBUG["Debug · 독립 카메라 Activity"]
  WORKOUT --> RELEASE["Release · 기존 운동 흐름"]
  DEBUG --> CAMERA["카메라 권한 + CameraX + ImageAnalysis"]
  RELEASE --> RELEASE_SCOPE["테스트 Activity · 카메라 권한 · CameraX 제외"]
```

[12개 모듈의 책임과 의존성](docs/architecture.md) · [Debug 카메라 분리 결정](docs/decisions/0001-debug-camera-input.md)

## Troubleshooting

**Activity Task 공유 오류를 실기기에서 발견하고 수정했습니다.**

| 단계 | 관찰 및 조치 |
| --- | --- |
| **발견 · 개발자** | FitMate를 실행한 채 홈에서 카메라 테스트 아이콘을 누르면 기존 FitMate 화면이 다시 열렸습니다. |
| **분석 · Codex** | Debug 병합 매니페스트를 확인했습니다. 두 Activity가 앱 기본 Task Affinity를 공유해 기존 태스크가 전면으로 돌아오는 증상과 일치했습니다. |
| **수정 · Codex** | Debug 카메라 Activity에만 `${applicationId}.cameraTest`를 지정했습니다. 기존 MainActivity의 내비게이션과 실행 모드는 유지했습니다. |
| **재검증 · 개발자** | 기존 앱을 종료하지 않고 두 런처와 최근 앱에서 각각 전환했습니다. 기존 FitMate 화면 유지, 카메라 프리뷰·프레임 수신, 홈 복귀와 재실행을 확인했습니다. |

[트러블슈팅과 빌드 검증](docs/ai-development/debug-camera-input.md#트러블슈팅--카메라-런처가-기존-fitmate-화면을-표시) · [수정 전후 실기기 결과](docs/experiments/pixel8-camera-input.md)

## AI-Assisted Development

| 역할 | 기여 |
| --- | --- |
| ![ChatGPT · 요구사항과 설계](https://img.shields.io/badge/ChatGPT-%EC%9A%94%EA%B5%AC%EC%82%AC%ED%95%AD%EA%B3%BC%20%EC%84%A4%EA%B3%84-1B7049?style=flat-square) | 요구사항 정의, 기술 후보 비교, 설계 검토를 지원합니다. |
| ![Codex · 구현과 검증](https://img.shields.io/badge/Codex-%EA%B5%AC%ED%98%84%EA%B3%BC%20%EA%B2%80%EC%A6%9D-4338CA?style=flat-square) | 저장소 분석, 구현, 빌드·테스트, 문서화를 지원합니다. |
| ![Developer · 판단과 승인](https://img.shields.io/badge/Developer-%ED%8C%90%EB%8B%A8%EA%B3%BC%20%EC%8A%B9%EC%9D%B8-075CB4?style=flat-square) | 기술 선택을 결정하고, 코드를 검토하며, 직접 실기기에서 확인한 뒤 변경을 승인합니다. |

```mermaid
flowchart TB
  I["Issue"] --> R["요구사항 분석 · ChatGPT"]
  R --> D["기술 설계 · ChatGPT"]
  D --> H["개발자 검토"]
  H --> C["구현 · Codex"]
  C --> B["빌드 및 테스트 · Codex"]
  B --> T["실기기 검증 · Developer"]
  T --> S["트러블슈팅 · Developer + Codex"]
  S -->|"수정 후 재검증"| C
  S -->|"검증 완료"| P["PR · Developer 검토"]
  P --> M["Merge · Developer 최종 승인"]

  classDef chat fill:#D9F4E8,stroke:#13845D,color:#0C402F
  classDef codex fill:#EDE4FF,stroke:#7550B5,color:#382365
  classDef developer fill:#DDEFFF,stroke:#1767B4,color:#143F69
  classDef shared fill:#F2EDF8,stroke:#75658C,color:#392A4B
  class R,D chat
  class C,B codex
  class I,H,T,P,M developer
  class S shared
```

PR에는 AI가 제안하거나 구현한 범위와 개발자가 직접 검증한 결과를 구분합니다. [AI 개발 기록](docs/ai-development/README.md) · [협업 규칙](AGENTS.md)

## Development Roadmap

| 단계 | 상태 | 확인한 결과 또는 다음 범위 |
| --- | --- | --- |
| Phase 0 · 개발 환경 | ![완료](https://img.shields.io/badge/%EC%99%84%EB%A3%8C-1B7049?style=flat-square) | JDK·SDK 환경과 휴대폰·Wear OS Debug 빌드 검증 |
| Phase 1 · AI 개발 환경 | ![완료](https://img.shields.io/badge/%EC%99%84%EB%A3%8C-1B7049?style=flat-square) | 개발 규칙, 이슈·PR 템플릿, 기술 결정 및 검증 기록 정비 |
| Phase 2 · 카메라와 랜드마크 | ![개발 중](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%A4%91-075CB4?style=flat-square) | **Debug CameraX 구현과 실기기 검증 완료**. 모델 선정과 랜드마크 인식은 개발 예정 |
| Phase 3 · 관절 각도와 반복 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 각도 계산과 반복 판정, 종목별 검증 |
| Phase 4 · 수행 화면과 자세 피드백 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 기존 수행 화면 통합, 추적 품질에 따른 피드백 |
| Phase 5 · 확장 검토 | ![개발 예정](https://img.shields.io/badge/%EA%B0%9C%EB%B0%9C%20%EC%98%88%EC%A0%95-8A5209?style=flat-square) | 대상 종목 확대와 저장·서버 연동 범위 검토 |

**검증 범위** · 운동 모듈 Debug 단위 테스트, 휴대폰·Wear OS Debug 빌드, 변형별 병합 매니페스트 확인, 휴대폰 카메라 실기기 재검증을 완료했습니다. 워치 연동 실기기 테스트와 Release APK 전체 빌드·실행은 미실행입니다. [상세 로드맵](docs/roadmap.md) · [CameraX 검증 기록](docs/ai-development/debug-camera-input.md)

## Documentation

| 분류 | 문서 |
| --- | --- |
| 설계와 계획 | [개발 로드맵](docs/roadmap.md) · [아키텍처](docs/architecture.md) · [기술 의사결정](docs/decisions/README.md) |
| 실험과 검증 | [기술 실험](docs/experiments/README.md) · [Phase 0 환경 검증](docs/ai-development/phase-0-environment-verification.md) · [카메라 실기기 검증](docs/experiments/pixel8-camera-input.md) |
| AI 개발과 협업 | [AI 개발 기록](docs/ai-development/README.md) · [CameraX 구현·검증 기록](docs/ai-development/debug-camera-input.md) · [AGENTS.md](AGENTS.md) |

## Getting Started

```bash
git clone https://github.com/kimdoyeon1234/FitMate-Extended.git
cd FitMate-Extended
```

1. Android Studio에서 프로젝트를 열고 **Gradle JDK 21**과 **Android SDK 36**을 설정한 뒤 Gradle Sync를 실행합니다. 최소 API는 휴대폰 25, Wear OS 30입니다.
2. 휴대폰과 Wear OS Debug 변형을 빌드합니다.

```powershell
.\gradlew.bat :app:assembleDebug :wear:assembleDebug
```

macOS·Linux에서는 `./gradlew :app:assembleDebug :wear:assembleDebug`를 사용합니다.

| 실행 대상 | 실행 방법 |
| --- | --- |
| **FitMate Android** | 휴대폰이나 에뮬레이터에 Android Studio의 `app` 실행 구성을 배포합니다. 서버 설정은 팀 프로젝트의 기존 실행 안내를 참고합니다. |
| **FitMate Wear OS** | Wear OS 기기나 에뮬레이터에 `wear` 실행 구성을 배포합니다. |
| **Debug 카메라 테스트** | 휴대폰 `app` Debug 빌드 설치 후 별도 런처 **FitMate 카메라 테스트**를 열고 카메라 권한을 허용합니다. 로그인이나 운동 세션 시작 없이 테스트할 수 있습니다. |

## 기존 팀 프로젝트 · FitMate

**원본 팀 프로젝트** · [FitMate Frontend](https://github.com/fitmate-team/frontend) · [FitMate Backend](https://github.com/fitmate-team/backend)

<img src="app/src/main/res/mipmap-xxhdpi/ic_launcher.png" alt="팀 FitMate 운동화 앱 로고" width="48" />

**팀 기여** · 김나영 (AI·Backend), 김민서 (Backend), 김도연 (Frontend), 김지아 (Frontend)

<details>
<summary><strong>팀 FitMate 원본 소개 · 기능, 앱 화면, 아키텍처, 실행 방법 및 팀원 보기</strong></summary>

<div align="center">
<h1>FitMate 🏋️</h1>

<h3>운동은 나에게 맞아야 하니까</h3>

<p><strong>Fitness Should Fit You</strong></p>
<p>AI 기반 개인 맞춤형 운동 관리 서비스</p>

<p align="center">
  <img src="images/fitmate-cover.png" alt="대표 이미지" width="100%" />
</p>

</div>

## ✨ 주요 기능

### 1. 맞춤형 루틴 만들기

**AI에게 맡기기**

운동할 요일과 시간, 환경을 설정하면 AI가 개인의 목표와 운동 수준에 맞춰 주간 루틴을 생성합니다. 운동 종목과 순서, 중량과 반복 횟수 등을 제안하고 추천 이유와 예상 소요 시간을 함께 제공합니다. 사용자는 매일 어떤 운동을 얼마나 해야 할지 정하는 부담을 줄일 수 있습니다.

<p align="center">
  <img src="images/flow-1-ai-delegate.png" alt="AI에게 맡기기" width="760" />
</p>

**AI와 함께 만들기**

원하는 운동을 직접 선택하면서 필요한 단계에서 AI의 추천을 받을 수 있습니다. 자신의 운동 기록을 참고한 운동량 추천을 활용하고, 완성한 루틴의 주요 운동 부위와 예상 소요 시간을 확인합니다.

<p align="center">
  <img src="images/flow-2-ai-together.png" alt="AI와 함께 만들기" width="760" />
</p>

### 2. 상황에 맞게 루틴 변경하기

**당일 재추천**은 오늘 운동할 장소나 가능한 시간이 달라졌을 때 사용합니다. 유지 가능한 운동은 남기고 필요한 종목과 운동량을 조정합니다. 사용자는 AI의 변경안을 적용하거나 기존 루틴을 직접 수정할 수 있습니다.

<p align="center">
  <img src="images/flow-3-today-recommend.png"
       alt="당일 루틴 재추천"
       width="760" />
</p>

**주간 재생성**은 이미 수행한 기록을 보존하면서 남은 운동 일정을 다시 구성합니다. AI에게 재생성을 맡기거나 직접 구성하는 방식을 선택할 수 있어, 일정이 바뀌어도 계획 전체를 처음부터 작성할 필요가 없습니다.

<p align="center">
  <img src="images/flow-4-weekly-regenerate.png"
       alt="주간 루틴 재생성"
       width="760" />
</p>

### 3. 계획한 운동 진행하기

운동 가이드를 확인하고 계획한 순서에 따라 운동을 진행합니다. 세트 진행 상황과 운동 및 휴식 시간을 관리하며, 완료한 세트 수와 수행 시간을 기록합니다.

스마트워치 연동을 통해 운동 중 심박수와 운동 진행 상태를 확인할 수 있도록 구성합니다.

<p align="center">
  <img src="images/flow-5-workout-run.png"
       alt="운동 진행 및 가이드"
       width="500" />
</p>

**스마트워치 연동 (Wear OS)**

스마트워치를 통해 오늘의 운동을 확인하고, 휴대폰을
직접 조작하지 않아도 운동을 진행할 수 있습니다.
운동 중 중량, 반복 횟수, 세트 진행 상황 및 휴식 시간을
확인할 수 있습니다.

또한 실시간 심박수를 모니터링하고, 심박수가 지나치게
높아질 경우 경고를 제공하여 안전한 운동을 지원합니다.

운동 완료 후에는 휴대폰과 운동 기록을 동기화하며,
수집된 심박수와 운동 수행 데이터를 이후 AI 맞춤형
루틴 생성 및 운동 강도 조정에 활용합니다.

<p align="center">
  <img src="images/FE_11_Watch_Start.png" width="23%" />
  <img src="images/FE_13_Watch_Exercise.png" width="23%" />
  <img src="images/FE_12_Watch_Rest.png" width="23%" />
  <img src="images/FE_14_Watch_Complete.png" width="23%" />
</p>

<p align="center">
  운동 시작 → 운동 수행 → 세트 간 휴식 → 운동 완료
</p>

### 4. 기록과 성장 확인하기

날짜별 운동 결과와 월별 운동 횟수, 운동 시간을 조회할 수 있습니다. 신체 지표와 운동별 중량 변화, 출석률을 확인하며 자신의 운동 과정을 점검합니다.

<p align="center">
  <img src="images/flow-6-record-growth.png"
       alt="운동 기록 및 성장 분석"
       width="500" />
</p>

### 5. 운동 결과에 맞춰 운동량 조정하기

운동을 마치면 실제 수행량과 체감 난이도 등을 바탕으로 운동별 난이도를 분석합니다. AI는 너무 쉽거나 어려웠던 운동의 중량과 운동량을 어떻게 바꿀지 제안합니다.

사용자가 조정안을 선택하면, 이후 자동으로 생성하거나 재생성하는 루틴에 같은 종목이 포함될 때 반영합니다. 실제 운동 경험을 다음 계획에 활용해 자신에게 맞는 운동 강도를 찾아갈 수 있습니다.

<p align="center">
  <img src="images/flow-7-workload-adjust.png"
       alt="운동 분석 및 AI 운동량 조정"
       width="500" />
</p>

### 6. 개인 운동 프로필 및 환경 관리

사용자는 자신의 신체 정보, 운동 목표, 운동 경력, 운동 가능 시간과 부담 부위 등을 관리할 수 있습니다.

헬스장, 집, 야외 등 운동 장소별로 사용 가능한 운동기구를 등록하고, 피하고 싶은 운동을 설정하여 개인에게 적합한 루틴을 추천받을 수 있습니다.

## 🛠️ 기술 스택과 아키텍처

### 기술 스택

| 구분 | 기술 |
| --- | --- |
| 언어 | Kotlin |
| UI | Jetpack Compose, Material 3 |
| 아키텍처 | Clean Architecture, MVVM |
| 프로젝트 구조 | Multi-Module Architecture |
| 의존성 주입 | Hilt, KSP |
| 비동기 처리 | Kotlin Coroutines, Flow |
| 상태 관리 | ViewModel, StateFlow |
| 네트워크 | Retrofit, OkHttp |
| 인증 | JWT 기반 인증 |
| 화면 이동 | Navigation Compose |
| 디자인 | Figma, Compose Design System |
| 빌드 | Gradle Kotlin DSL, Gradle Wrapper |
| 협업 | Git, GitHub |

### 개발 환경

| 구분 | 환경 |
| --- | --- |
| IDE | Android Studio |
| Kotlin | 2.0.21 |
| Android Gradle Plugin | 8.13.2 |
| Minimum SDK | API 25 |
| Compile SDK | API 36 |
| Target SDK | API 36 |

의존성과 버전은 프로젝트의 Gradle 설정 및 Version Catalog에서 확인할 수 있습니다.

### 프로젝트 아키텍처

FitMate는 기능 확장과 유지보수를 고려하여 Clean Architecture와 Multi-Module 구조를 적용했습니다.

UI, 비즈니스 로직, 데이터 처리의 책임을 분리하고, 각 계층이 독립적으로 변경될 수 있도록 구성했습니다.

<p align="center">
  <img src="images/frontend-architecture.svg"
       alt="FitMate Frontend Architecture"
       width="100%" />
</p>

### 모듈 구성

| 모듈 | 역할 |
| --- | --- |
| `app` | 애플리케이션 진입점, 전체 Navigation 및 의존성 연결 |
| `domain` | 비즈니스 모델 및 Repository 인터페이스 정의 |
| `data` | API 통신, DTO 변환 및 Repository 구현 |
| `presentation:designsystem` | 공통 색상, 폰트, 아이콘 및 UI 컴포넌트 관리 |
| `presentation:feature` | 기능별 화면 및 ViewModel 관리 |

### 프로젝트 구조

```text
FitMate/
├── app/
│   └── 애플리케이션 진입점 및 Navigation
│
├── domain/
│   ├── model/
│   └── repository/
│
├── data/
│   ├── remote/
│   ├── repository/
│   └── mapper/
│
└── presentation/
    ├── designsystem/
    │   ├── component/
    │   ├── theme/
    │   └── resources/
    │
    └── feature/
        ├── auth/
        ├── home/
        ├── routine/
        ├── workout/
        ├── record/
        └── mypage/
```

### 아키텍처 선택 이유

**Clean Architecture**

화면 구현과 데이터 처리 로직을 분리하여 서버 API 또는 UI가 변경되더라도 다른 계층에 미치는 영향을 최소화하고자 적용했습니다.

**Multi-Module**

기능별 책임과 의존성을 분리하여 여러 개발자가 동시에 작업할 때 발생할 수 있는 코드 충돌을 줄이고, 기능 단위의 유지보수와 확장이 가능하도록 구성했습니다.

**MVVM**

ViewModel에서 화면에 필요한 데이터와 상태를 관리하고, Compose UI는 해당 상태를 기반으로 화면을 구성합니다.

API 요청, 로딩, 성공 및 실패 상태를 UI와 분리하여 관리함으로써 일관된 사용자 경험을 제공하도록 설계했습니다.

**Hilt**

Repository와 ViewModel 등에서 필요한 의존성을 직접 생성하지 않고 주입받도록 구성했습니다. 객체 간 결합도를 낮추고 의존성 관리를 일관되게 유지하기 위해 사용했습니다.

### 데이터 처리 및 API 연동

<p align="center">
  <img src="images/frontend-data-flow.svg"
       alt="FitMate Data Flow & API Integration"
       width="100%" />
</p>

사용자의 입력과 이벤트는 ViewModel을 통해 처리합니다.

Repository에서 서버와 통신하고 응답 데이터를 Domain Model로 변환합니다. ViewModel은 처리 결과에 따라 StateFlow를 갱신하며, Compose UI는 상태 변화를 관찰하여 화면에 반영합니다.

데이터 요청 중에는 로딩 상태를 표시하고, 요청에 실패한 경우 오류 메시지와 재시도 기능을 제공합니다.

데이터 수정 기능은 서버 요청이 성공한 이후 화면을 이동하도록 구성하여 사용자에게 실제 저장 결과를 전달합니다.

### 화면 구성 및 Navigation

FitMate는 Navigation Compose를 사용하여 화면 간 이동을 관리합니다.

하단 Navigation은 사용자가 주요 기능에 쉽게 접근할 수 있도록 다섯 개의 탭으로 구성했습니다.

<p align="center">
  <img src="images/frontend-navigation.svg"
       alt="FitMate Screen Composition & Navigation"
       width="100%" />
</p>

화면 이동 시 중복된 화면이 쌓이지 않도록 Back Stack을 관리하고, 주요 탭의 화면 상태를 유지할 수 있도록 구성했습니다.

## 🎨 UI/UX 및 디자인 시스템

FitMate는 Figma에서 설계한 UI를 기반으로 Jetpack Compose를 사용하여 화면을 구현했습니다.

기능별 화면에서 일관된 사용자 경험을 제공하기 위해 공통 디자인 요소를 Design System 모듈에서 관리합니다.

| 구분 | 구성 |
| --- | --- |
| Color | 브랜드 컬러 및 상태별 색상 |
| Typography | 공통 폰트 및 텍스트 스타일 |
| Shape | 버튼, 카드 등의 모서리 형태 |
| Spacing | 화면 여백 및 컴포넌트 간격 |
| Component | 버튼, 카드, 상단바 등 공통 UI |
| Resource | 아이콘 및 이미지 리소스 |

공통 컴포넌트와 디자인 토큰을 활용하여 중복되는 UI 코드를 줄이고, 디자인 변경 시 여러 화면에 일관되게 반영할 수 있도록 구성했습니다.

Compose Preview를 활용하여 앱 전체를 실행하지 않고도 개별 화면과 컴포넌트를 확인하며 개발했습니다.

## 🚀 실행 방법

Android Studio와 Android SDK를 준비합니다.

<details>
<summary>Android 앱 실행 방법 펼치기</summary>

### 1. 저장소 복제

```bash
git clone https://github.com/fitmate-team/frontend.git
cd frontend
```

### 2. 프로젝트 열기

Android Studio에서 복제한 프로젝트의 루트 디렉터리를 엽니다.

Gradle Sync를 실행하여 프로젝트에 필요한 의존성을 설치합니다.

### 3. Android SDK 설정

프로젝트에서 사용하는 Android SDK를 설치합니다.

- Minimum SDK: API 25
- Compile SDK: API 36
- Target SDK: API 36

Android Studio의 SDK Manager에서 필요한 SDK를 설치할 수 있습니다.

### 4. 서버 연결 설정

FitMate Backend 서버와 통신할 수 있도록 프로젝트의 API Base URL 설정을 확인합니다.

로컬 백엔드 서버를 Android Emulator에서 실행하는 경우 호스트 PC의 서버에 접근하기 위해 `10.0.2.2` 주소를 사용할 수 있습니다.

실제 기기에서 실행하는 경우 접근 가능한 서버 주소를 사용합니다.

인증 정보와 API 키 등 민감한 정보는 저장소에 커밋하지 않습니다.

### 5. 앱 실행

Android Emulator 또는 실제 Android 기기를 연결합니다.

Android Studio에서 `app` 실행 구성을 선택한 후 Run 버튼을 눌러 앱을 실행합니다.

### 6. 빌드 확인

macOS / Linux

```bash
./gradlew assembleDebug
```

Windows

```powershell
.\gradlew assembleDebug
```

빌드가 완료되면 다음 경로에서 Debug APK를 확인할 수 있습니다.

```text
app/build/outputs/apk/debug/app-debug.apk
```

</details>

## 🔗 관련 저장소

- [FitMate Backend](https://github.com/fitmate-team/backend)

## 👥 팀원

| 이름 | 담당 기능 | GitHub |
| --- | --- | --- |
| 김나영 | AI, Backend | [nayeong29](https://github.com/nayeong29) |
| 김민서 | Backend | [Linaeformin](https://github.com/Linaeformin) |
| 김도연 | Frontend | [kimdoyeon1234](https://github.com/kimdoyeon1234) |
| 김지아 | Frontend | [Lemon0610](https://github.com/Lemon0610) |

</details>
