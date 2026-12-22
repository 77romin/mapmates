#!/bin/sh
# 국내 관광지 초기 데이터(seed-kr.sql.gz)를 만든다. 내 PC 에서 한 번만 돌리면 된다.
# SSAFY 가 준 ssafy_trip DB(한국관광공사 국문 관광정보)가 로컬 MySQL 에 있어야 한다.
# 파일은 git 에 올리지 않고 서버로 직접 옮긴다. 넣는 방법은 README.md 의 "관광지 데이터" 를 본다.
#
#   DB_USER=ssafy MYSQL_PWD=비밀번호 sh make-seed.sh
set -e
DB_USER="${DB_USER:-ssafy}"
SRC="${SRC_DB:-ssafy_trip}"
TMP=mapmates_seed_tmp
OUT="$(dirname "$0")/seed-kr.sql.gz"

if [ -z "$MYSQL_PWD" ]; then
  printf 'MySQL %s 비밀번호: ' "$DB_USER"
  stty -echo 2>/dev/null || true; read -r MYSQL_PWD; stty echo 2>/dev/null || true; echo
  export MYSQL_PWD
fi

# 새 스키마(V001)에 있는 컬럼만 골라 임시 DB 에 옮긴 뒤 덤프한다. 임시 DB 는 끝나면 지운다
mysql -u"$DB_USER" --default-character-set=utf8mb4 <<SQL
DROP DATABASE IF EXISTS $TMP;
CREATE DATABASE $TMP DEFAULT CHARACTER SET utf8mb4;
CREATE TABLE $TMP.sidos AS SELECT sido_code, sido_name FROM $SRC.sidos;
CREATE TABLE $TMP.contenttypes AS SELECT content_type_id, content_type_name FROM $SRC.contenttypes;
-- 제공 덤프는 39(음식점)의 이름이 '관광지' 로 잘못 들어 있다
UPDATE $TMP.contenttypes SET content_type_name = '음식점' WHERE content_type_id = 39;
CREATE TABLE $TMP.guguns AS
  SELECT sido_code, gugun_code, MAX(gugun_name) AS gugun_name FROM $SRC.guguns GROUP BY sido_code, gugun_code;
CREATE TABLE $TMP.attractions AS
  SELECT no, content_id, title, content_type_id, area_code, si_gun_gu_code, first_image1, first_image2,
         map_level, latitude, longitude, tel, addr1, addr2, homepage, overview
  FROM $SRC.attractions;
SQL

# INSERT IGNORE 라서 두 번 넣어도 이미 있는 줄은 건너뛴다
mysqldump -u"$DB_USER" --default-character-set=utf8mb4 --no-create-info --complete-insert --insert-ignore \
  --skip-triggers --no-tablespaces --skip-comments --set-gtid-purged=OFF \
  "$TMP" sidos contenttypes guguns attractions | gzip > "$OUT"

mysql -u"$DB_USER" -e "DROP DATABASE $TMP"
echo "만들었다: $OUT ($(du -h "$OUT" | cut -f1))"
