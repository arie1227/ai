#!/usr/bin/env bash
# フロントエンドをビルドし、指定したバックエンド（go または java）から配信して起動する（http://localhost:${SERVER_PORT:-8080}）。
# 使い方: ./app-run.sh [go|java]   （省略時は go）
# 前提: Node.js 20.19 以上が PATH にあること。DB（ec-site/docker）が起動していること。
#       go の場合は Go 1.27 以上、java の場合は Java 21 が PATH にあること（Gradle は Wrapper を使うので不要）。
# サーバーの標準出力・標準エラーは画面に出しつつ APP_LOG_FILE（既定 ec-site/ec-site-web/logs/app.log）へ追記する。
# 画面試験（ec-site/ec-site-test/01_単体試験/screen-test）の appLog はこのファイルの打鍵中の増分を証跡にする。
# 開発時にフロントエンドを編集しながら確認する場合は、このスクリプトの代わりに
#   (cd backend-go && go run ./cmd/server) と (cd frontend && npm run dev) を別々に起動する。
set -euo pipefail

cd "$(dirname "$0")"

# 引数の誤りはフロントエンドのビルド前に検出する
BACKEND="${1:-go}"
case "$BACKEND" in
  go | java) ;;
  *)
    echo "エラー: バックエンドの指定が不正です: $BACKEND" >&2
    echo "使い方: ./app-run.sh [go|java]   （省略時は go）" >&2
    exit 2
    ;;
esac

if [ ! -f .env ]; then
  echo "エラー: ec-site/ec-site-web/.env が見つかりません。.env.example をコピーして値を設定してください。" >&2
  exit 1
fi
set -a
source .env
set +a

(
  cd frontend
  if [ ! -d node_modules ]; then
    npm ci
  fi
  npm run build
)

# Resolve before cd so a relative APP_LOG_FILE is relative to ec-site-web/.
APP_LOG_FILE="${APP_LOG_FILE:-logs/app.log}"
mkdir -p "$(dirname "$APP_LOG_FILE")"
APP_LOG_FILE="$(cd "$(dirname "$APP_LOG_FILE")" && pwd)/$(basename "$APP_LOG_FILE")"
echo "サーバーログ: $APP_LOG_FILE"
exec > >(tee -a "$APP_LOG_FILE") 2>&1

# STATIC_DIR（既定 ../frontend/dist）は作業ディレクトリ相対のため、各バックエンドのディレクトリを cwd にして起動する
case "$BACKEND" in
  go)
    cd backend-go
    exec go run ./cmd/server
    ;;
  java)
    cd backend-java
    ./gradlew -q bootJar
    exec java -jar build/libs/ec-site-backend.jar
    ;;
esac
