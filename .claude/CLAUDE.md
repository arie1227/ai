# .claude/CLAUDE.md

リポジトリルートの skill（`.claude/skills/*/SKILL.md`）に関するガイド。skill を使うときはリポジトリルートを cwd にして Claude Code を起動する。skill 一覧と工程・分類の対応表の正本はリポジトリルートの `@Skills要件.md`（skill を追加・改名したらこの表も更新する）。

単体試験の skill／エージェント（`write-unit-case-*` / `review-unit-case-*` / `write-playwright-unit-test` / `run-playwright-unit-test`、`unit-case-writer` / `unit-case-reviewer`）は `ec-site/ec-site-test/01_単体試験/` に独自の `.claude/` を持つ。詳細は [単体試験の CLAUDE.md](../ec-site/ec-site-test/01_単体試験/CLAUDE.md) を参照。

## オーケストレータ／リーフ構成（コードレビュー系）

`review-implementation` は子 skill（`review-implementation-against-design-doc` / `-for-bugs` / `-for-performance` / `-for-security`）の `SKILL.md` を順に Read し、その手順に従って実行する（ファイル読み込みによる委譲。同一モデル・同一コンテキスト）。子の1つが失敗しても後続は継続し、最後に観点ごとの実行状態（成功／未実施／失敗）と指摘件数を集約して報告する。未実施・失敗分は指摘件数に含めない。

## skill を新規作成・改修するときの書き方

既存 skill に合わせて以下を踏襲する（単体試験側の skill 固有の書き方は単体試験の CLAUDE.md を参照）。

- frontmatter は `name` / `description`。description は日本語で、発火フレーズ例（「〜して」）と他 skill との違いを含める。
- 本文は `$ARGUMENTS` から入力を読む番号付き手順。不足・曖昧な入力は独断で補わずユーザーに確認し、既存ファイルの上書き前にも確認する。サブエージェント内で動く skill・エージェントは質問できないので、「要確認事項」「要判断」として結果に返す。
- 末尾に「スコープ外」セクションを置き、他 skill との境界を明記する。
- 実装・レビュー系 skill は「実装先プロジェクトは設計書の場所と一致しない」前提でユーザーに確認する。差分系（`-diff`、`review-implementation`）は比較基準のコミット ID を自動提案しない。
- skill から他の skill・テンプレートのパスは リポジトリルート基準の `.claude/skills/...` で書く。
