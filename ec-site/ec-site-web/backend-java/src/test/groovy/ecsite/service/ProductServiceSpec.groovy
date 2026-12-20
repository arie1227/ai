package ecsite.service

import spock.lang.Specification

class ProductServiceSpec extends Specification {

    def "ページ番号は未指定・数値以外・1未満・範囲外なら1にする"() {
        expect:
        ProductService.normalizePage(raw, totalPages) == expected

        where:
        raw   | totalPages | expected
        null  | 2          | 1
        ''    | 2          | 1
        'abc' | 2          | 1
        '0'   | 2          | 1
        '-1'  | 2          | 1
        '2'   | 2          | 2
        '3'   | 2          | 1
        '1'   | 0          | 1
        '１'  | 2          | 1
    }

    def "カテゴリIDは空・数値以外なら指定なし、数値なら存在しなくてもそのまま使う"() {
        expect:
        ProductService.parseCategoryId(null) == null
        ProductService.parseCategoryId('') == null
        ProductService.parseCategoryId('abc') == null
        ProductService.parseCategoryId('999') == 999L
    }

    def "LIKE のワイルドカードは文字として一致させるためにエスケープする"() {
        expect:
        ProductService.escapeLike(input) == expected

        where:
        input       | expected
        'coffee'    | 'coffee'
        '100%'      | '100\\%'
        'a_b'       | 'a\\_b'
        'back\\sl'  | 'back\\\\sl'
    }
}
