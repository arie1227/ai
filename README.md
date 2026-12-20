# ec-site

検証用 ECサイトアプリ（React + Go / Java 差し替え可能）、設計書、画面試験ツールを管理します。

## 構成

| ディレクトリ | 内容 |
|---|---|
| `ec-site-docs/` | 検証用アプリの設計書（`基本設計/`・`詳細設計/`）と画面・API・バッチ設計書テンプレート（`テンプレート/`） |
| `ec-site/ec-site-web/` | 検証用 ECサイトアプリ（フロントエンド React、バックエンド Go または Java） |
| `ec-site/docker/` | PostgreSQL の Docker 定義 |
| `ec-site/ec-site-common/`・`ec-site-batch/`・`ec-site-infra/` | 空（今後追加） |
| `ec-site/ec-site-test/01_単体試験/` | 単体試験項目票の作成・レビュー・実施のスキル／エージェントと、画面試験ツール |
| `diagrams/` | システム構成図などの図解 HTML |

## 検証用 ECサイトアプリ

商品一覧・商品検索・カート・購入・会員登録を備えた ECサイトです。

- フロントエンド: React / TypeScript / Vite / React Router（`ec-site/ec-site-web/frontend`）
- バックエンド: JWT 認証の JSON API。Go 版と Java 版があり差し替え可能（実装例は `ec-site-docs/基本設計/ec-site-システム構成設計書.md` の 1.4）
- DB: PostgreSQL 17（Docker、`ec-site/docker`）。スキーマと初期データは `ec-site/docker/postgresql/initdb/` で作成

```bash
# DB 起動（ec-site/docker で。事前に .env.example を .env にコピーして値を設定）
docker compose up -d

# アプリ起動（ec-site/ec-site-web で。事前に .env.example を .env にコピーして値を設定）
./app-run.sh       # Go 版（既定・http://localhost:8080）
./app-run.sh java  # Java 版
```

- [画面一覧](ec-site-docs/詳細設計/01_画面設計書/ec-site-画面一覧.md)
- [画面共通仕様書](ec-site-docs/詳細設計/01_画面設計書/ec-site-画面共通仕様書.md)
- [API一覧](ec-site-docs/詳細設計/02_API設計書/ec-site-API一覧.md)
- [テーブル定義書](ec-site-docs/基本設計/ec-site-テーブル定義書.md)
- [DB再作成手順](ec-site/docker/DB再作成手順.md)

## 画面試験

画面試験は Playwright CLI で実行し、操作ごとのスクリーンショット、操作前後の PostgreSQL、S3、EC2 内ログを確認します。

- [スキルによる試験準備・実施手順](ec-site/ec-site-test/01_単体試験/screen-test/試験準備・実施手順.md)
- [コード作成スキル](ec-site/ec-site-test/01_単体試験/.claude/skills/write-playwright-unit-test/SKILL.md)
- [試験実施スキル](ec-site/ec-site-test/01_単体試験/.claude/skills/run-playwright-unit-test/SKILL.md)
- [構築手順書](ec-site/ec-site-test/01_単体試験/screen-test/構築手順書.md)
- [試験ツール](ec-site/ec-site-test/01_単体試験/screen-test/)
- スキル一覧: `~/workspace/ai-settings/docs/@Skills要件.md`
