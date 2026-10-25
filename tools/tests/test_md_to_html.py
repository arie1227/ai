"""ファイル指定・一括変換と異常入力の動作を検証する。"""

from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from urllib.parse import unquote


SCRIPT = Path(__file__).resolve().parents[1] / "md_to_html.py"


class ConversionTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def run_tool(self, path):
        return subprocess.run(
            [sys.executable, str(SCRIPT), str(path)],
            capture_output=True, text=True,
        )

    def test_file_converts_japanese_tables_and_code_and_overwrites(self):
        source = self.root / "日本語.md"
        source.write_text(
            '\ufeff# 日本語\n\n|列|値|\n|---|---|\n|名前|商品|\n\n'
            '```python\nprint("<商品>")\n```\n', encoding="utf-8",
        )
        output = source.with_suffix(".html")
        output.write_text("以前の内容", encoding="utf-8")
        result = self.run_tool(source)
        self.assertEqual(result.returncode, 0, result.stderr)
        html = output.read_text(encoding="utf-8")
        for expected in ('<!DOCTYPE html>', '<meta charset="utf-8">',
                         '<h1>日本語</h1>', '<table>', '<code class="language-python">',
                         '&lt;商品&gt;'):
            self.assertIn(expected, html)
        self.assertNotIn("以前の内容", html)

    def test_folder_only_converts_direct_markdown_files(self):
        for name in ("a.md", "b.MD", "ignored.txt"):
            (self.root / name).write_text("# 見出し", encoding="utf-8")
        nested = self.root / "nested"
        nested.mkdir()
        (nested / "c.md").write_text("# 子", encoding="utf-8")
        result = self.run_tool(self.root)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(sorted(p.name for p in self.root.glob("*.html")),
                         ["a.html", "b.html"])
        self.assertFalse((nested / "c.html").exists())
        self.assertFalse((self.root / "ignored.html").exists())

    def test_empty_folder_succeeds(self):
        self.assertEqual(self.run_tool(self.root).returncode, 0)

    def test_missing_or_non_markdown_file_is_rejected(self):
        text = self.root / "input.txt"
        text.write_text("内容", encoding="utf-8")
        for path in (text, self.root / "missing.md"):
            with self.subTest(path=path):
                self.assertEqual(self.run_tool(path).returncode, 2)

    def test_invalid_utf8_reports_failure_and_continues(self):
        (self.root / "a.md").write_bytes(b"\xff")
        (self.root / "b.md").write_text("# 成功", encoding="utf-8")
        result = self.run_tool(self.root)
        self.assertEqual(result.returncode, 1)
        self.assertIn("変換失敗", result.stderr)
        self.assertFalse((self.root / "a.html").exists())
        self.assertTrue((self.root / "b.html").exists())




class RenderingTests(unittest.TestCase):
    def convert(self, markdown_text):
        with tempfile.TemporaryDirectory() as temp:
            source = Path(temp) / "t.md"
            source.write_text(markdown_text, encoding="utf-8")
            result = subprocess.run(
                [sys.executable, str(SCRIPT), str(source)],
                capture_output=True, text=True,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            return source.with_suffix(".html").read_text(encoding="utf-8")

    def test_style_is_embedded_in_head(self):
        html = self.convert("|a|b|\n|---|---|\n|1|2|\n")
        self.assertIn("<style>", html)
        self.assertIn("border-collapse", html)
        self.assertLess(html.index("<style>"), html.index("</head>"))
        self.assertIn("<table>", html)

    def test_list_directly_after_paragraph(self):
        html = self.convert("注記:\n- 一つ目\n- 二つ目\n")
        self.assertIn("<ul>", html)
        self.assertEqual(html.count("<li>"), 2)

    def test_two_space_nested_list(self):
        html = self.convert("- 親\n  - 子\n")
        self.assertEqual(html.count("<ul>"), 2)

    def test_relative_md_links_become_html(self):
        html = self.convert(
            "[a](./a.md) [b](../b.md#x) [c](./C.MD) [d](./日本語.md#見出し)\n"
            "[e](https://example.com/x.md) [f](#top)\n\n"
            "```\n[g](./g.md)\n```\n"
        )
        hrefs = [unquote(h) for h in re.findall(r'href="([^"]*)"', html)]
        self.assertEqual(hrefs, ["./a.html", "../b.html#x", "./C.html",
                                 "./日本語.html#見出し",
                                 "https://example.com/x.md", "#top"])
        self.assertIn("[g](./g.md)", html)

    def test_bold_before_fullwidth_paren_and_japanese(self):
        html = self.convert("の**トリガー**（説明）・**停止条件**（説明）を設計\n")
        self.assertEqual(html.count("<strong>"), 2)
        self.assertNotIn("**", html)

    def test_bold_closing_after_fullwidth_paren_is_not_bold(self):
        # CommonMarkの仕様上の制限（READMEに記載）
        html = self.convert("の**トリガー（説明）**を設計\n")
        self.assertNotIn("<strong>", html)


if __name__ == "__main__":
    unittest.main()
