"""Markdownファイルを同じフォルダのHTMLへ変換する。"""

import argparse
from html import escape
from pathlib import Path
import re
import sys

from markdown_it import MarkdownIt

STYLE = """\
:root {
  --fg: #1f2328; --bg: #ffffff; --muted: #59636e; --border: #d1d9e0;
  --head-bg: #eef2f7; --zebra: #f7f9fb; --code-bg: #f3f4f6;
  --quote-bg: #f6f8fa; --quote-bar: #8b9bb0; --link: #0969da;
}
@media (prefers-color-scheme: dark) {
  :root {
    --fg: #e6edf3; --bg: #0d1117; --muted: #9198a1; --border: #3d444d;
    --head-bg: #1c232c; --zebra: #121820; --code-bg: #1a2029;
    --quote-bg: #131a22; --quote-bar: #56677c; --link: #58a6ff;
  }
}
body {
  max-width: 960px; margin: 2rem auto; padding: 0 1rem;
  font-family: -apple-system, "Hiragino Sans", "Yu Gothic", "Noto Sans JP", sans-serif;
  line-height: 1.8; color: var(--fg); background: var(--bg);
  overflow-wrap: anywhere;
}
h1, h2 { padding-bottom: .3em; border-bottom: 1px solid var(--border); }
h1 { font-size: 2em; margin: 1.2em 0 .8em; }
h2 { font-size: 1.5em; margin: 2em 0 .8em; }
h3 { font-size: 1.25em; margin: 1.6em 0 .6em; }
h4, h5, h6 { font-size: 1.05em; margin: 1.4em 0 .5em; }
a { color: var(--link); }
ul, ol { padding-left: 2em; }
li + li { margin-top: .2em; }
hr { border: 0; border-top: 1px solid var(--border); margin: 2em 0; }
table {
  display: block; max-width: 100%; overflow-x: auto;
  border-collapse: collapse; border-spacing: 0; margin: 1em 0;
  line-height: 1.6;
}
th, td { border: 1px solid var(--border); padding: .5em .8em; text-align: left; vertical-align: top; }
th { background: var(--head-bg); font-weight: 600; white-space: nowrap; }
tbody tr:nth-child(even) { background: var(--zebra); }
code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: .9em; background: var(--code-bg); padding: .15em .4em; border-radius: 4px;
}
pre { background: var(--code-bg); padding: 1em; border-radius: 6px; overflow-x: auto; line-height: 1.5; }
pre code { background: none; padding: 0; font-size: .9em; }
blockquote {
  margin: 1em 0; padding: .4em 1em; color: var(--muted);
  background: var(--quote-bg); border-left: 4px solid var(--quote-bar);
}
blockquote > :first-child { margin-top: 0; }
blockquote > :last-child { margin-bottom: 0; }
"""

_EXTERNAL = re.compile(r"^(?:[A-Za-z][A-Za-z0-9+.-]*:|//|#|/)")
_MD_PATH = re.compile(r"^([^?#]*)\.md(?=[?#]|$)", re.IGNORECASE)


def rewrite_md_href(href: str) -> str:
    """相対パスの.mdリンクを.htmlへ書き換える（外部URL・絶対パス・#のみは対象外）。"""
    if _EXTERNAL.match(href):
        return href
    return _MD_PATH.sub(lambda m: m.group(1) + ".html", href, count=1)


def _rewrite_links(tokens) -> None:
    for token in tokens:
        if token.type == "link_open":
            href = token.attrGet("href")
            if href:
                token.attrSet("href", rewrite_md_href(href))
        if token.children:
            _rewrite_links(token.children)


def render(text: str) -> str:
    """MarkdownをCommonMark（表を有効化）でHTML断片に変換する。"""
    parser = MarkdownIt("commonmark").enable("table")
    tokens = parser.parse(text)
    _rewrite_links(tokens)
    return parser.renderer.render(tokens, parser.options, {})


def convert(source: Path) -> Path:
    """UTF-8のMarkdownを読み、同名のHTMLを上書きする。"""
    body = render(source.read_text(encoding="utf-8-sig"))
    document = (
        '<!DOCTYPE html>\n<html lang="ja">\n<head>\n'
        '<meta charset="utf-8">\n'
        '<meta name="viewport" content="width=device-width, initial-scale=1">\n'
        f"<title>{escape(source.stem)}</title>\n"
        f"<style>\n{STYLE}</style>\n"
        f"</head>\n<body>\n{body}\n</body>\n</html>\n"
    )
    destination = source.with_suffix(".html")
    destination.write_text(document, encoding="utf-8")
    return destination


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Markdownを同じフォルダのHTMLへ変換します（既存HTMLは上書き）。"
    )
    parser.add_argument("path", type=Path, help=".mdファイルまたはフォルダ")
    target = parser.parse_args(argv).path
    if target.is_dir():
        sources = sorted(
            path for path in target.iterdir()
            if path.is_file() and path.suffix.lower() == ".md"
        )
    elif target.is_file() and target.suffix.lower() == ".md":
        sources = [target]
    else:
        parser.error("存在する.mdファイルまたはフォルダを指定してください。")

    if not sources:
        print("変換対象の.mdファイルがありません。")
        return 0

    failed = False
    for source in sources:
        try:
            destination = convert(source)
        except (OSError, UnicodeError) as error:
            print(f"変換失敗: {source}: {error}", file=sys.stderr)
            failed = True
        else:
            print(f"生成: {destination}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
