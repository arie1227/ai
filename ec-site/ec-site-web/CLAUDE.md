# ec-site-web/CLAUDE.md

検証用アプリ（`ec-site/ec-site-web/`）のガイド。パスはリポジトリルート基準で書く。

- ECサイト（商品一覧・検索・カート・購入・会員登録）。基本設計は `ec-site-docs/基本設計/`、画面設計は `ec-site-docs/詳細設計/01_画面設計書/`、API設計は `ec-site-docs/詳細設計/02_API設計書/`。旧Todoの設計書は削除済みで、現在のアプリにTodo実装はない。
- フロントエンド `frontend/`: React 19 / TypeScript / Vite / React Router の SPA。API 呼び出しは `src/api/client.ts` に集約し、全リクエストに `X-Requested-With: XMLHttpRequest` を付ける。
- バックエンド `backend-go/`（Go / Gin / GORM）および `backend-java/`（Java 21 / Spring Boot / MyBatis）/ PostgreSQL 17（Docker）。Go 版は `handler`（入力チェック）→ `service`（業務ロジック・トランザクション）→ `repository` → `model` 構成。認証は JWT を HttpOnly Cookie `ec-site_token` に入れる。
- スキーマと初期データは `ec-site/docker/postgresql/initdb/`（`01_init.sql`・`03_seed.sql`）で作成し、アプリはスキーマを変更しない（Go 版は GORM の `AutoMigrate` を使わない）。initdb はボリュームが空の初回起動時のみ実行されるため、変更したら `ec-site/docker/DB再作成手順.md` に従って作り直す。
- 事前準備: `ec-site/docker/.env` と `ec-site/ec-site-web/.env` をそれぞれ `.env.example` からコピーして値を埋める（`.env` は Git 管理外。`JWT_SECRET` は32文字以上。`ec-site/docker/.env` の `POSTGRES_PLAYWRIGHT_PASSWORD` は compose の必須変数）。Node.js 20.19 以上が必要（Homebrew の Node が壊れている環境では `ec-site/ec-site-test/01_単体試験/screen-test/.runtime/` の Node 22 を PATH に足す）。

```bash
# DB 起動（ec-site/docker で）
docker compose up -d

# アプリ起動／停止（ec-site/ec-site-web で）
./app-run.sh       # .env を読み込み、frontend をビルドして backend-go から配信（http://localhost:8080）。サーバーログは logs/app.log にも追記
./app-run.sh java  # backend-java から配信
./app-stop.sh      # SERVER_PORT（既定 8080）で待ち受けるプロセスを停止

# 開発時は別々に起動（frontend は http://localhost:5173、/api は 8080 へ proxy）
(cd backend-go && go run ./cmd/server)   # .env の値を環境変数に読み込んでおく
(cd frontend && npm run dev)

# テスト・ビルド
(cd backend-go && go vet ./... && go test ./...)
(cd backend-go && go test ./internal/handler -run TestValidateSignup)   # 単一テスト
(cd backend-java && ./gradlew test)                                    # Java 版単体テスト
(cd frontend && npm run build)        # tsc による型チェック + vite build
```
