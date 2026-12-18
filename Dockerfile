# GitHub Actions(.github/workflows/deploy.yml)가 ./gradlew bootJar로 만든 jar를 실행만 한다.
# 로컬에서 만들 때: ./gradlew bootJar && docker build -t packhub .
FROM eclipse-temurin:17-jre
# GHCR 패키지를 이 저장소와 연결한다 (GITHUB_TOKEN으로 push하려면 필요)
LABEL org.opencontainers.image.source=https://github.com/PackHub-platform/packhub-backend
RUN useradd --system --no-create-home packhub
WORKDIR /app
COPY build/libs/packhub-0.0.1-SNAPSHOT.jar app.jar
USER packhub
EXPOSE 8080
# 프로필·비밀값은 이미지에 넣지 않는다. 서버의 env 파일(SPRING_PROFILES_ACTIVE 포함)로 받는다
ENTRYPOINT ["java", "-jar", "app.jar"]
