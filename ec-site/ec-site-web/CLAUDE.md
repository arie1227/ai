# ec-site-web/CLAUDE.md

検証用アプリ（`ec-site/ec-site-web/`）のガイド。パスはリポジトリルート基準で書く。

- ECサイト（商品一覧・検索・カート・購入・会員登録）。基本設計は `ec-site-docs/基本設計/`、画面設計は `ec-site-docs/詳細設計/01_画面設計書/`、API設計は `ec-site-docs/詳細設計/02_API設計書/`。旧Todoの設計書は削除済みで、現在のアプリにTodo実装はない。
- フロントエンド `frontend/`: React 19 / TypeScript / Vite / React Router の SPA。API 呼び出しは `src/api/client.ts` に集約し、全リクエストに `X-Requested-With: XMLHttpRequest` を付ける。
- バックエンド `backend-go/`（Go / Gin / GORM）および `backend-java/`（Java 21 / Spring Boot / MyBatis）/ PostgreSQL 17（Docker）。Go 版は `handler`（入力チェック）→ `service`（業務ロジック・トランザクション）→ `repository` → `model` 構成。Java 版は `web`（Controller）から `service` を経由して `mapper` を呼び、MyBatis が `src/main/resources/mapper/` の SQL を実行する。認証は JWT を HttpOnly Cookie `ec-site_token` に入れる。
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
# DB 接続情報と JWT の設定を環境変数に用意し、次のどちらかを起動する
(cd backend-java && ./gradlew bootRun)
(cd backend-go && go run ./cmd/server)
(cd frontend && npm run dev)

# テスト・ビルド
(cd backend-go && go vet ./... && go test ./...)
(cd backend-go && go test ./internal/handler -run TestValidateSignup)   # 単一テスト
(cd backend-java && ./gradlew test)                                    # Java 版単体テスト
(cd frontend && npm run build)        # tsc による型チェック + vite build
```

## API と実装ファイルの対応

| 番号 | メソッドとパス | Go（`backend-go/internal/handler/`） | Java（`backend-java/src/main/java/ecsite/web/`） |
| --- | --- | --- | --- |
| A-01 | `GET /api/me` | `auth_handler.go` | `AuthController.java` |
| A-02 | `POST /api/auth/signup` | `auth_handler.go` | `AuthController.java` |
| A-03 | `POST /api/auth/login` | `auth_handler.go` | `AuthController.java` |
| A-04 | `POST /api/auth/logout` | `auth_handler.go` | `AuthController.java` |
| A-05 | `GET /api/categories` | `product_handler.go` | `ProductController.java` |
| A-06 | `GET /api/products` | `product_handler.go` | `ProductController.java` |
| A-07 | `GET /api/products/:id` | `product_handler.go` | `ProductController.java` |
| A-08 | `GET /api/cart` | `cart_handler.go` | `CartController.java` |
| A-09 | `POST /api/cart/items` | `cart_handler.go` | `CartController.java` |
| A-10 | `PATCH /api/cart/items/:cartItemId` | `cart_handler.go` | `CartController.java` |
| A-11 | `DELETE /api/cart/items/:cartItemId` | `cart_handler.go` | `CartController.java` |
| A-12 | `GET /api/checkout` | `checkout_handler.go` | `OrderController.java` |
| A-13 | `POST /api/orders` | `order_handler.go` | `OrderController.java` |
| A-14 | `GET /api/orders/:orderNumber` | `order_handler.go` | `OrderController.java` |
