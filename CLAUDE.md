# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## リポジトリの目的と構成

Claude Code 用の skill 群（設計書からの実装・レビュー・単体試験票の作成/レビュー/実行）と、その検証用 ECサイトアプリ（React + Go）を管理するリポジトリ。このファイルは各ディレクトリへの案内で、詳細は下表の各 `CLAUDE.md` に書く（そのディレクトリ配下のファイルを扱うときに読み込まれる）。

| ディレクトリ | 内容 | 詳細 |
|---|---|---|
| `.claude/` | 設計書からの実装・コードレビューの skill（`skills/*/SKILL.md`） | [.claude/CLAUDE.md](.claude/CLAUDE.md) |
| `ec-site/ec-site-web/` | 検証用 ECサイトアプリ（フロントエンド React、バックエンド Go）。起動・テストのコマンドもここ | [CLAUDE.md](ec-site/ec-site-web/CLAUDE.md) |
| `ec-site/docker/` | PostgreSQL の Docker 定義（スキーマ `01_init.sql`・初期データ `03_seed.sql`） | [DB再作成手順](ec-site/docker/DB再作成手順.md) |
| `ec-site/ec-site-test/01_単体試験/` | 単体試験項目票の作成・レビュー・実施 skill／エージェント一式（`.claude/`）、画面試験ツール `screen-test/`、成果物 `01_画面/`（`00_templates/` テンプレート、`01_試験項目/` 試験項目票、`02_試験結果/` 実施結果） | [CLAUDE.md](ec-site/ec-site-test/01_単体試験/CLAUDE.md) |
| `ec-site-docs/` | ECサイトの設計書（下記） | — |
| `docs/` | AI・Claude Code・Codex の学習メモ。`01_基礎知識`〜`06_参考資料` のテーマ別フォルダ構成で、目次は [docs/README.md](docs/README.md)。`codex/` は学習用 CLI | [docs/README.md](docs/README.md) |

- `ec-site-docs/基本設計/` … システム構成設計書・ER図・テーブル定義書
- `ec-site-docs/詳細設計/` … `01_画面設計書/`（画面一覧・画面共通仕様・各画面設計書）、`02_API設計書/`（API一覧・API共通仕様・APIごとの設計書）、`03_バッチ設計書/`（現状は空）
- `ec-site-docs/テンプレート/` … 設計書のテンプレート。`画面設計書_{画面名称}.md`（画面項目定義／入力チェック内容／画面処理の3章構成）、`API設計書_{API名称}.md`（API詳細／関連資料）、`バッチ設計書_{バッチ名称}.md`（入出力／処理フロー／エラー処理／ログ・終了コード／関連資料）。各ファイル内に使い方と記述方針あり
- `ec-site/ec-site-common/`・`ec-site-batch/`・`ec-site-infra/`、`ec-site/ec-site-test/02_結合試験/`・`03_総合試験/` は `.gitkeep` のみの空ディレクトリ。
- `docs/` 配下（`docs/codex/` の学習用 CLI を含む）はコミット対象かどうか未確定のため `git status` に未追跡として表示されるが、`git add` の対象に含めない。

## skill を使うときの cwd

skill 定義は `.claude/skills/*/SKILL.md`（リポジトリルート）。writer / reviewer などのサブエージェント定義はこのリポジトリには置かず、ユーザー全体の `~/.claude/agents/` を使う（正本は `~/ai-common/agents/`。編集・反映の手順は `~/ai-common/README.md`）。**skill を使うときはリポジトリルートを cwd にして Claude Code を起動する**（`.claude/` がそこにあり、skill 内の相対パスもリポジトリルート基準で解決される）。**ただし単体試験項目票の作成・レビュー・実施（`write-unit-case-*` / `review-unit-case-*` / `write-playwright-unit-test` / `run-playwright-unit-test` と `unit-case-writer` / `unit-case-reviewer` エージェント）は `ec-site/ec-site-test/01_単体試験/` に独自の `.claude/` と `.mcp.json` を持つため、これらを使うときは `ec-site/ec-site-test/01_単体試験/` を cwd にして Claude Code を起動する**（設計書 `../../../ec-site-docs/詳細設計/` やアプリ `../../ec-site-web/` は相対パスで参照する）。

skill 一覧と工程・分類の対応表の正本はリポジトリルートの `@Skills要件.md`。skill を追加・改名したらこの表も更新する。

## どの作業でどの CLAUDE.md を読むか

- skill の新規作成・改修、コードレビュー系 skill の構成 → [.claude/CLAUDE.md](.claude/CLAUDE.md)
- アプリの起動・DB・テスト・ビルド → [ec-site-web の CLAUDE.md](ec-site/ec-site-web/CLAUDE.md)
- 単体試験項目票（Writer/Reviewer）・Playwright CLI 画面試験 → [01_単体試験の CLAUDE.md](ec-site/ec-site-test/01_単体試験/CLAUDE.md)（cwd が `01_単体試験/` でないときは自動では読み込まれないので、明示的に Read する）
