# 서버 배포

서버 한 대에 Docker Compose 로 세 가지를 띄운다.

| 컨테이너 | 하는 일 |
|---|---|
| `web` | 빌드한 화면을 내보내고, `/api` 와 `/images` 요청을 `back` 으로 넘긴다. 도메인의 HTTPS 인증서를 자동으로 받는다 (Caddy) |
| `back` | Spring Boot API 서버 |
| `db` | MySQL 8.4. 처음 뜰 때 `back/sql/migration` 을 번호 순서대로 실행한다 |

화면과 API 가 같은 주소를 쓴다. 주소는 `.env` 의 두 값(`SITE_ADDRESS`, `PUBLIC_URL`)으로만 정한다.

## 배포 전 체크리스트

- [ ] 서버의 22, 80, 443 포트가 열려 있고, 도메인이 서버 IP 를 가리킨다
- [ ] `.env` 에 주소 두 개, DB 비밀번호 두 개, `JWT_SECRET` 을 넣었다
- [ ] `.env` 에 메일(`SPRING_MAIL_*`) 값을 넣었다. **비어 있으면 이메일 가입이 막힌다** (가입 전 이메일 인증, A18).
      Gmail 은 계정 비밀번호가 아니라 2단계 인증을 켠 뒤 만드는 앱 비밀번호를 넣는다
- [ ] 구글·카카오 콘솔에 콜백 주소를 등록하고 키를 `.env` 에 넣었다 (안 넣으면 소셜 로그인만 꺼진다)
- [ ] `.env` 에 LLM 키(`SPRING_AI_OPENAI_API_KEY`)를 넣었다 (안 넣으면 말로 찾기와 추천 이유 설명만 꺼진다)
- [ ] 관광지 데이터를 넣었다 (아래 "관광지 데이터"). 안 넣으면 장소 검색과 지도가 비어 있다
- [ ] `.env` 에 `MAPMATES_SCHEDULING_ENABLED` 를 넣지 않았다. `false` 면 만료·자동 마감·평가 공개 배치가 멈춘다
- [ ] 관리자 계정을 만들었다 (아래 "관리자 계정")

## 서버 준비

- Ubuntu 서버 한 대. 메모리는 2GB 를 권한다. 세 컨테이너가 쉬고 있을 때 800MB 쯤 쓰고, 서버에서 이미지를 빌드할 때 더 든다
- 1GB 서버라면 스왑을 먼저 만든다

  ```
  sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
  ```

- 방화벽(AWS 는 보안 그룹)에서 22, 80, 443 을 연다. 3306 과 8080 은 열지 않는다
- 도메인의 A 레코드를 서버 IP 로 둔다. 인증서를 받으려면 도메인이 이 서버를 가리키고 80, 443 이 열려 있어야 한다
- Docker 를 설치한다

  ```
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker $USER   # 다시 로그인하면 sudo 없이 쓸 수 있다
  ```

## 처음 띄우기

```
git clone https://github.com/77romin/mapmates.git
cd mapmates/allfiles/deploy
cp .env.example .env
nano .env          # 주소, DB 비밀번호, JWT_SECRET 을 채운다
docker compose up -d --build
docker compose ps
docker compose logs -f back
```

GitLab 에서 받을 때는 `allfiles`, `back`, `front` 를 같은 폴더에 나란히 받는다.

`.env` 에 꼭 넣을 값은 다섯 개다: `SITE_ADDRESS`, `PUBLIC_URL`, `DB_PASSWORD`, `DB_ROOT_PASSWORD`, `JWT_SECRET`.
소셜 로그인, 메일, LLM 키는 비워 두면 그 기능만 꺼진다.

## 소셜 로그인 콜백 주소

구글·카카오 콘솔에 아래 주소를 등록하고, 받은 키를 `.env` 에 넣은 뒤 `docker compose up -d` 로 다시 띄운다.

- `{PUBLIC_URL}/api/auth/oauth2/google/callback`
- `{PUBLIC_URL}/api/auth/oauth2/kakao/callback`

## 코드가 바뀌었을 때

```
cd mapmates && git pull
cd allfiles/deploy && docker compose up -d --build
```

주소(`PUBLIC_URL`)는 화면을 빌드할 때 굳어진다. 주소를 바꿨으면 `--build` 를 꼭 붙인다.

## DB

- 마이그레이션은 DB 를 **처음 만들 때만** 자동으로 실행된다. 그 뒤에 생긴 파일은 손으로 실행한다

  ```
  docker compose exec -T db sh -c 'mysql -umapmates -p"$MYSQL_PASSWORD" mapmates3' < ../../back/sql/migration/V003__설명.sql
  ```

- 백업

  ```
  docker compose exec -T db sh -c 'mysqldump -umapmates -p"$MYSQL_PASSWORD" --no-tablespaces mapmates3' > backup.sql
  ```

- DB 와 올린 사진은 Docker 볼륨에 남는다. `docker compose down` 은 지우지 않고, `docker compose down -v` 는 **전부 지운다**

## 관광지 데이터

마이그레이션은 테이블만 만든다. 장소 검색과 지도에 쓰는 데이터는 따로 넣는다.

1. 내 PC 에서 파일을 만든다. SSAFY 가 준 `ssafy_trip` DB 가 로컬 MySQL 에 있어야 한다

   ```
   DB_USER=ssafy MYSQL_PWD=비밀번호 sh make-seed.sh      # deploy/seed-kr.sql.gz (약 3MB) 가 생긴다
   ```

2. 서버로 옮긴다. 이 파일은 git 에 올리지 않는다

   ```
   scp seed-kr.sql.gz ubuntu@서버주소:~/mapmates/allfiles/deploy/
   ```

3. 서버에서 넣는다. 두 번 넣어도 이미 있는 줄은 건너뛴다

   ```
   gunzip -c seed-kr.sql.gz | docker compose exec -T db sh -c 'mysql -umapmates -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 mapmates3'
   ```

들어가는 것은 국내 데이터다: 시도 17건, 구군 234건, 유형 8건, 장소 약 50,900건.
해외 나라·도시(`countries`, `cities`)와 해외 장소는 들어 있지 않다.

## 관리자 계정

가입한 뒤 DB 에서 역할을 바꾼다.

```
docker compose exec db sh -c 'mysql -umapmates -p"$MYSQL_PASSWORD" mapmates3 -e "UPDATE members SET role=\"ADMIN\" WHERE email=\"관리자 이메일\""'
```

## 내 PC 에서 시험하기

`.env` 에 `SITE_ADDRESS=:80`, `PUBLIC_URL=http://localhost:8088`, `HTTP_PORT=8088`, `HTTPS_PORT=8443` 을 넣고 띄우면 http://localhost:8088 에서 열린다.
