# Markdown → HTML変換

Python 3.10以上で使用できます。

## 準備

リポジトリのルートで実行します。

```bash
python3 -m venv tools/.venv
tools/.venv/bin/python -m pip install -r tools/requirements.txt
```

## 使用方法

```bash
# ファイル指定
tools/.venv/bin/python tools/md_to_html.py path/to/document.md

# フォルダ指定（直下の.mdファイルのみ）
tools/.venv/bin/python tools/md_to_html.py path/to/folder
```

- 元ファイルと同じフォルダに、同名の `.html` を生成します。既存HTMLは上書きします。
- 入力はUTF-8（BOM付きも可）、出力はUTF-8です。
- CommonMark準拠（markdown-it-py）で変換します。表とフェンス付きコードブロックにも対応します。
- 以前のPython-Markdown版から変換ライブラリを変更したため、既存HTMLを再変換するとリストや強調の解釈が以前と変わる場合があります。
- 制限: 全角括弧などの記号の直後に閉じの `**` があり、その直後に文字が続く形（例: `**トリガー（説明）**を`）は、CommonMarkの規則で太字になりません。`**トリガー**（説明）を` のように太字の範囲を文字側に寄せてください。
- 見た目用のCSSをHTMLに埋め込みます（外部ファイル不要、ダークモード対応）。
- Markdownリンクのうち相対パスの `.md`（`.MD`も可）は `.html` に書き換えます（`#見出し` などは保持）。外部URL・絶対パス・コードブロック内は対象外です。日本語名のリンクはURLエンコード形式で出力されます。
- Markdown内に直接書いたHTML（`<a href="x.md">` など）はそのまま出力され、書き換えません。
- 対象が0件の場合は正常終了します。引数が不正な場合は終了コード2、読み書きに失敗した場合は1を返します。一括変換では他ファイルの処理を継続します。

## 検証

```bash
tools/.venv/bin/python -m unittest discover -s tools/tests -v
tools/.venv/bin/python -m compileall -q tools/md_to_html.py tools/tests
```
