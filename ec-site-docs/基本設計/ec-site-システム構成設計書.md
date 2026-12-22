# ec-site システム構成設計書

ECサイトアプリの構成・設計方針・起動構成を定義する。画面仕様は `../詳細設計/01_画面設計書/`、API仕様は `../詳細設計/02_API設計書/` を参照。

## 1. 前提

### 1.1 構成

- **フロントエンド**: React（TypeScript）による SPA。ビルドは Vite、画面遷移は React Router で行う。画面はすべてブラウザ側で描画し、データはバックエンドの JSON API から取得する。
- **バックエンド**: JSON API。認証は JWT、パスワードハッシュは bcrypt で行う。実装言語は Go / Java のいずれでもよく、同一のAPI仕様・DBスキーマに従う（実装例は 1.4）。
- **DB**: PostgreSQL 17（`ec-site/docker`）。スキーマはDDL（`ec-site/docker/postgresql/initdb/01_init.sql`）で作成し、アプリはスキーマを変更しない。
- **レイヤー構成（バックエンド）**: 入力チェック（リクエスト・レスポンスの変換を含む）→ 業務ロジック（トランザクション）→ DBアクセス（テーブルに対応するモデルを使う）の責務に分ける。パッケージ名・ファイル配置は実装ごとに定める。
- **対象外**: 管理画面（商品・カテゴリ登録、注文ステータス変更）、注文履歴画面、配送先住所の編集・削除画面、会員情報変更・退会、パスワード再設定、実際の決済処理。

### 1.2 ディレクトリ構成

```
ec-site/ec-site-web/
├── frontend/                  # React（バックエンド実装によらず共通）
│   ├── package.json
│   ├── vite.config.ts
│   └── src/
│       ├── main.tsx
│       ├── App.tsx            # ルーティング定義
│       ├── api/               # API クライアント
│       ├── components/        # 共通ヘッダー・メッセージ表示・ルートガード等
│       ├── pages/             # 画面コンポーネント
│       └── utils/             # 金額・日時の表示形式
├── backend-go/                # バックエンド実装例（Go）→ 1.4
└── backend-java/              # バックエンド実装例（Java）→ 1.4
```

### 1.3 起動構成

| 用途 | 構成 |
|---|---|
| 開発時 | バックエンド `http://localhost:8080`、フロントエンド開発サーバー（Vite）`http://localhost:5173`。Vite の proxy で `/api` をバックエンドへ転送する（ブラウザからは同一オリジンに見える） |
| 試験・本番 | フロントエンドをビルド（`npm run build`）し、バックエンドが `frontend/dist` の静的ファイルを配信する。`/api` 以外のパスで該当ファイルが無い場合は `index.html` を返す（SPA のルーティング用）。アクセス先は `http://localhost:8080` の1つ |

- バックエンドの設定は環境変数で与える（DB接続情報、`JWT_SECRET`、`SERVER_PORT`、`COOKIE_SECURE`、`STATIC_DIR`）。`ec-site/ec-site-web/.env.example` に項目を列挙する。
- 日時はすべて日本時間（`Asia/Tokyo`）で扱う。

### 1.4 バックエンド実装例（付録）

バックエンドはいずれの実装も同一のAPI仕様・DBスキーマに従い、`app-run.sh [go|java]` で切り替える。以下は実装ごとの構成例であり、設計上の制約ではない。

| 実装 | ディレクトリ | 技術 | 構成 |
|---|---|---|---|
| Go | `ec-site/ec-site-web/backend-go/` | Go + Gin、DBアクセスは GORM | `cmd/server/main.go`（起動・ルーティング）、`internal/` 配下に `config`・`model`・`repository`・`service`・`handler`・`middleware`・`auth` |
| Java | `ec-site/ec-site-web/backend-java/` | Java 21、Spring Boot 3、MyBatis、Gradle | `src/main/java/ecsite/Application.java`（起動）、同階層に `config`・`auth`・`web`・`service`・`mapper`・`model`・`apperr`、`src/main/resources/mapper/` に SQL 定義（XML） |

APIごとの実装ファイルの対応は `ec-site/ec-site-web/CLAUDE.md` に記載する（設計書には書かない）。
