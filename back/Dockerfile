# 백엔드 이미지. 빌드와 실행을 나눠서 실행 이미지에는 JRE 와 jar 만 둔다.
# 설정은 이미지에 넣지 않고 환경 변수로 준다 (allfiles/deploy 의 docker-compose.yml, .env).

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
# 윈도우에서 받은 mvnw 는 줄 끝이 CRLF 일 수 있다
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
COPY src src
# 테스트는 로컬 MySQL 이 있어야 돌아서 이미지 빌드에서는 건너뛴다
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests package \
    && cp target/mapmates-*.jar /app/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/app.jar app.jar
# 메모리가 1GB 인 서버를 기준으로 잡았다. 서버가 크면 .env 의 JAVA_OPTS 로 늘린다
ENV JAVA_OPTS="-Xms128m -Xmx384m"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
