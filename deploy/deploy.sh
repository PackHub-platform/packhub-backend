#!/usr/bin/env bash
# dev 서버(EC2)에서 실행한다: ~/deploy.sh <이미지 태그(커밋 SHA)>
# GitHub Actions가 main에 push될 때 SSH로 부른다. 되돌릴 때는 이전 커밋 SHA로 직접 실행한다.
# 이 파일을 고치면 서버의 ~/deploy.sh에 다시 복사한다 (자동으로 바뀌지 않는다).
set -euo pipefail

IMAGE=ghcr.io/packhub-platform/packhub-backend
NAME=packhub
ENV_FILE=/etc/packhub/packhub.env   # root만 읽을 수 있어 sudo cat으로 읽어 넘긴다
CURRENT_FILE="$HOME/packhub.current" # 지금 떠 있는 태그
NEW_TAG="${1:?사용법: ~/deploy.sh <커밋 SHA>}"
PREV_TAG=$(cat "$CURRENT_FILE" 2>/dev/null || true)

sudo test -r "$ENV_FILE" # 읽을 수 없으면 여기서 멈춘다 (빈 설정으로 띄우지 않게)

start() {
  docker run -d --name "$NAME" --restart unless-stopped \
    -p 127.0.0.1:8080:8080 \
    --env-file <(sudo cat "$ENV_FILE") \
    -e TZ=UTC \
    --log-opt max-size=50m --log-opt max-file=5 \
    "$IMAGE:$1"
}

healthy() { # 5초마다, 최대 2분
  for _ in $(seq 1 24); do
    curl -fsS http://127.0.0.1:8080/actuator/health > /dev/null && return 0
    sleep 5
  done
  return 1
}

docker pull "$IMAGE:$NEW_TAG"

# 컨테이너는 항상 하나만 띄운다 (결제 스케줄러가 두 번 돌지 않게). 처리 중인 요청은 최대 60초 기다린다
docker stop -t 60 "$NAME" 2> /dev/null || true
docker rm "$NAME" 2> /dev/null || true

# 시작이 실패해도(포트 충돌 등) 스크립트를 끝내지 않고 아래 되돌리기로 간다
if start "$NEW_TAG" && healthy; then
  echo "$NEW_TAG" > "$CURRENT_FILE"
  docker image prune -af --filter "until=168h" > /dev/null # 7일 지난 안 쓰는 이미지 정리 (필요하면 GHCR에서 다시 받는다)
  echo "배포 완료: $NEW_TAG"
  exit 0
fi

echo "상태 확인 실패: $NEW_TAG" >&2
docker logs --tail 100 "$NAME" >&2 || true
docker rm -f "$NAME" || true
if [ -n "$PREV_TAG" ]; then
  start "$PREV_TAG"
  echo "이전 버전으로 되돌렸습니다: $PREV_TAG (새 마이그레이션이 적용됐다면 DB를 직접 확인한다)" >&2
fi
exit 1
