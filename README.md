# ossref-api

아키텍처를 참고할 수 있는 오픈소스 추천 서비스 **ossref-web**의 백엔드 API 서버입니다.

---

## 기술 스택

- Java 21
- Spring Boot 3.4.4
- Spring Batch
- Spring Data JPA
- H2 (개발) / MySQL (운영)
- Flyway (DB 마이그레이션)
- Gradle 8.12 (멀티모듈)

---

## 아키텍처

Clean Architecture + DDD 기반 구조를 채택하고 있습니다.

```
ossref-api/
├── ossref-core/          # 핵심 모듈 (Clean Architecture)
│   └── src/main/java/com/ossref/core/
│       ├── domain/                        # Domain 레이어
│       │   └── repo/
│       │       ├── Repo.java              #   Aggregate Root (엔티티)
│       │       ├── RepoRepository.java    #   Port (인터페이스)
│       │       └── GithubPort.java        #   Output Port (GitHub 연동 추상화)
│       │
│       ├── application/                   # Application 레이어
│       │   └── repo/
│       │       ├── RepoQueryService.java  #   조회 유스케이스
│       │       ├── RepoSyncService.java   #   동기화 유스케이스
│       │       └── dto/                   #   유스케이스 입출력 DTO
│       │
│       └── infrastructure/                # Infrastructure 레이어
│           ├── persistence/
│           │   ├── RepoJpaRepository.java #   JPA Repository (Adapter)
│           │   └── RepoRepositoryImpl.java#   RepoRepository 구현체
│           └── github/
│               ├── GithubApiAdapter.java  #   GithubPort 구현체
│               └── dto/                   #   GitHub API 응답 DTO
│
├── ossref-api/           # REST API 모듈
│   └── src/main/java/com/ossref/api/
│       ├── controller/                    # API 엔드포인트
│       ├── dto/                           # HTTP 응답 DTO
│       └── config/                        # CORS, 예외 처리
│
├── ossref-batch/         # 배치 모듈 (Spring Batch)
│   └── src/main/java/com/ossref/batch/
│       └── job/
│           └── GithubSyncJobConfig.java   # GitHub 동기화 Chunk Job
│
├── Dockerfile
├── .github/workflows/ci-cd.yaml
└── build.gradle
```

### 의존성 방향

```
Controller(api) ──→ Application Service(core) ──→ Domain(core)
                                                       ↑
  Batch Job(batch) ──→ Application Service(core)   Infrastructure(core) 가 구현
```

- **Domain**: 비즈니스 규칙 + Port 인터페이스 (외부 의존 없음)
- **Application**: 유스케이스 오케스트레이션 (Port를 통해 인프라 접근)
- **Infrastructure**: Port 구현체 (JPA, GitHub API)
- **api/batch**: Application 레이어만 의존

ArchUnit 테스트로 이 의존성 방향이 자동 검증됩니다.

---

## API 엔드포인트

| Method | Path | 설명 |
|--------|------|------|
| GET | `/api/repos` | 레포지토리 목록 조회 (fw, arch, q, page, size 파라미터) |
| GET | `/api/repos/{id}` | 레포지토리 상세 조회 |
| GET | `/api/filters` | 프레임워크/아키텍처 필터 옵션 목록 |
| POST | `/api/admin/repos` | **(Admin)** GitHub URL을 던져 자동 분류·등록 (또는 명시 분류) |
| PATCH | `/api/admin/repos/{id}` | **(Admin)** 등록된 레포의 fw/arch/설명 수정 |
| DELETE | `/api/admin/repos/{id}` | **(Admin)** 등록된 레포 삭제 |

### 요청 예시

```bash
# 전체 목록
curl http://localhost:8080/api/repos

# 프레임워크 필터
curl http://localhost:8080/api/repos?fw=spring

# 검색
curl http://localhost:8080/api/repos?q=petclinic

# 상세 조회
curl http://localhost:8080/api/repos/1

# 필터 옵션
curl http://localhost:8080/api/filters
```

---

## 레포지토리 관리 (Admin)

GitHub URL을 던지면 시스템이 메타데이터·디렉토리 트리·빌드 파일을 수집해 **휴리스틱으로 프레임워크/아키텍처/컨벤션을 자동 분류**한 뒤 `repo` 테이블에 upsert합니다. 자동 분류가 부정확하면 PATCH로 수동 보정, 노이즈는 DELETE로 제거할 수 있습니다.

### 등록 (POST)

자동 분류만 사용:
```bash
curl -X POST http://localhost:8080/api/admin/repos \
  -H "X-Admin-Token: $OSSREF_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://github.com/thombergs/buckpal",
    "note": "Hexagonal Architecture 교과서적 사례. Port-Adapter 패턴 학습에 좋음."
  }'
```

분류를 직접 지정하려면 `fw`/`arch`/`archDescription` 필드를 함께 보냅니다 — 보낸 값이 자동 분류 결과를 덮어씁니다:
```bash
curl -X POST http://localhost:8080/api/admin/repos \
  -H "X-Admin-Token: $OSSREF_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://github.com/some/repo",
    "fw": "quarkus",
    "arch": "hexagonal",
    "archDescription": "GraalVM native 빌드까지 포함된 모범 사례"
  }'
```

| 필드 | 필수 | 설명 |
|---|---|---|
| `url` | ✅ | GitHub 레포 URL (`https://github.com/{owner}/{repo}`) |
| `note` | 선택 | 본인이 본 인사이트 한두 줄. 있으면 `archDescription`에 사용 (단, `archDescription`이 명시되면 그쪽 우선) |
| `fw` | 선택 | 명시값이 자동 분류 결과를 덮어씀 |
| `arch` | 선택 | 명시값이 자동 분류 결과를 덮어씀 |
| `archDescription` | 선택 | 가장 우선순위가 높은 인사이트 텍스트 |

`archDescription` 우선순위: `archDescription` > `note` > **자동 생성**(`"hexagonal 구조. 빌드: gradle, 테스트: test-directory, CI: github-actions"` 형태)

### 응답 (201 Created)
```json
{
  "id": 7,
  "owner": "thombergs",
  "name": "buckpal",
  "url": "https://github.com/thombergs/buckpal",
  "fw": "spring",
  "arch": "hexagonal",
  "archDescription": "Hexagonal Architecture 교과서적 사례. Port-Adapter 패턴 학습에 좋음."
}
```

### 수정 (PATCH)

자동 분류 결과가 마음에 안 들 때 일부 필드만 갱신:
```bash
curl -X PATCH http://localhost:8080/api/admin/repos/7 \
  -H "X-Admin-Token: $OSSREF_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "arch": "clean", "archDescription": "Clean Architecture 4-layer 분리" }'
```

`null`/생략된 필드는 변경되지 않습니다. 수정 가능 필드: `fw`, `arch`, `archDescription`, `desc`.

### 삭제 (DELETE)
```bash
curl -X DELETE http://localhost:8080/api/admin/repos/7 \
  -H "X-Admin-Token: $OSSREF_ADMIN_TOKEN"
```
응답: `204 No Content`

### 자동 분류 항목

| 분류 | 방식 | 결과 예시 |
|---|---|---|
| **fw** (프레임워크) | `build.gradle`/`package.json`/`pyproject.toml` 등의 의존성 키워드 룩업 | spring, nestjs, nextjs, fastapi, gin, ... |
| **arch** (아키텍처) | 디렉토리 패턴 룰 매칭 | hexagonal, clean, layered, feature-sliced, mvc, modular, unknown |
| **컨벤션 시그니처** | 트리 기반 휴리스틱 | 빌드 도구, 테스트 위치, CI 도구, 코드 스타일 도구, CONTRIBUTING/ADR 존재 |

분류가 매칭되지 않으면 `unknown`으로 저장되며, PATCH로 보정 가능합니다.

### 보안

- `X-Admin-Token` 헤더로 검증
- 토큰 미설정(`OSSREF_ADMIN_TOKEN` 비어있음) → 503 (admin 비활성)
- 토큰 불일치 → 401
- 헤더 토큰만 알면 어디서든 던질 수 있도록 함 (Slack/iOS Shortcut/CLI 등)

### 동일 레포 재제출

같은 `(owner, name)`으로 POST하면 INSERT가 아니라 **UPDATE**가 일어납니다. GitHub 메타데이터 갱신 + 분류 재실행 + (`archDescription`/`note` 있으면) 교체.

---

## 로컬 실행

### API 서버

```bash
./gradlew :ossref-api:bootRun
```

- 서버: `http://localhost:8080`
- H2 콘솔: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:ossref`)
- 시작 시 Flyway 마이그레이션으로 초기 데이터 6건이 자동 삽입됩니다.

### Batch 서버

```bash
GITHUB_TOKEN=ghp_xxxx ./gradlew :ossref-batch:bootRun
```

- `GITHUB_TOKEN` 환경변수 설정을 권장합니다 (미설정 시 GitHub API rate limit: 60회/시간).
- `spring.batch.job.enabled=false`로 설정되어 있어 앱 시작 시 자동 실행되지 않습니다.

---

## 배포

### 배포 흐름

```
main 브랜치 Push
    ↓
GitHub Actions (ci-cd.yaml)
    ├─ Gradle 빌드 + 테스트
    ├─ Docker 이미지 빌드 (멀티스테이지)
    ├─ GHCR에 이미지 푸시
    │   ├─ ghcr.io/ghghtygh/ossref-api:{commit-sha}
    │   └─ ghcr.io/ghghtygh/ossref-api:latest
    └─ k8s-manifests 레포 이미지 태그 업데이트
        ↓
    Kubernetes 배포 (ArgoCD 등)
```

### Docker 빌드

```bash
# 로컬 빌드
docker build -t ossref-api .

# 실행
docker run -p 8080:8080 ossref-api

# 환경변수 전달
docker run -p 8080:8080 \
  -e GITHUB_TOKEN=ghp_xxxx \
  -e SPRING_DATASOURCE_URL=jdbc:mysql://db:3306/ossref \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=secret \
  ossref-api
```

### GitHub Actions 필요 설정

| 구분 | 이름 | 설명 |
|------|------|------|
| Secret | `K8S_MANIFESTS_PAT` | k8s-manifests 레포 접근용 Personal Access Token |

`GITHUB_TOKEN`은 Actions에서 자동 제공됩니다 (GHCR 푸시용).

---

## 환경변수

| 변수 | 기본값 | 설명 |
|------|--------|------|
| `GITHUB_TOKEN` | (없음) | GitHub API 인증 토큰 |
| `OSSREF_ADMIN_TOKEN` | (없음) | `/api/admin/*` 호출용 토큰. 비어있으면 admin endpoint가 503으로 비활성됩니다 |
| `SERVER_PORT` | `8080` | API 서버 포트 |
| `SPRING_DATASOURCE_URL` | `jdbc:h2:mem:ossref` (local) / `jdbc:mysql://...` (prod) | DB 접속 URL |
| `SPRING_DATASOURCE_USERNAME` | `sa` | DB 사용자 |
| `SPRING_DATASOURCE_PASSWORD` | (빈 값) | DB 비밀번호 |

---

## 프론트엔드 연동

프론트엔드([ossref-web](https://github.com/ghghtygh/ossref-web))에서 이 API를 사용합니다.

Kubernetes 환경에서는 Ingress 레벨에서 `/api` 경로를 백엔드 서비스로 라우팅합니다.

```
ossref.gpglab.site
    ├── /      → ossref-web (nginx, port 80)
    └── /api   → ossref-api (Spring Boot, port 8080)
```
