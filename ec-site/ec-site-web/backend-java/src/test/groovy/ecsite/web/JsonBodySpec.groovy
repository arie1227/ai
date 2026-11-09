package ecsite.web

import org.springframework.mock.web.MockHttpServletRequest

import com.fasterxml.jackson.databind.ObjectMapper

import ecsite.apperr.ApiException
import spock.lang.Specification

class JsonBodySpec extends Specification {

    def mapper = new ObjectMapper()

    private JsonBody read(String body) {
        def request = new MockHttpServletRequest('POST', '/api/x')
        request.setContent(body.getBytes('UTF-8'))
        return JsonBody.read(request, mapper)
    }

    def "不正な JSON・空の本文・オブジェクト以外は 400 BAD_REQUEST"() {
        when:
        read(body)

        then:
        def e = thrown(ApiException)
        e.status() == 400
        e.code() == 'BAD_REQUEST'

        where:
        body << ['{', '', '[1]', '"x"', '123', 'true']
    }

    def "null リテラルは項目なしとして扱う"() {
        expect:
        read('null').string('name') == ''
    }

    def "項目欠落と null は空文字、未知の項目は無視する"() {
        given:
        def body = read('{"name": null, "unknown": 1}')

        expect:
        body.string('name') == ''
        body.string('email') == ''
    }

    def "文字列項目に文字列以外を入れると 400"() {
        when:
        read(json).string('name')

        then:
        thrown(ApiException)

        where:
        json << ['{"name": 1}', '{"name": true}', '{"name": []}', '{"name": {}}']
    }

    def "項目名は大文字小文字を区別せず、同名が複数あれば最後を採用する"() {
        expect:
        read('{"Name": "a"}').string('name') == 'a'
        read('{"name": "a", "NAME": "b"}').string('name') == 'b'
    }

    def "オブジェクト項目：null・欠落は null、オブジェクト以外は 400"() {
        expect:
        read('{"newAddress": null}').object('newAddress') == null
        read('{}').object('newAddress') == null
        read('{"newAddress": {"city": "x"}}').object('newAddress').string('city') == 'x'

        when:
        read('{"newAddress": "x"}').object('newAddress')

        then:
        thrown(ApiException)
    }

    def "整数は JSON の整数だけを受け付ける"() {
        given:
        def body = read(json)

        expect:
        JsonBody.integer(body.raw('quantity')) == expected

        where:
        json                                  | expected
        '{"quantity": 1}'                     | 1L
        '{"quantity": 10}'                    | 10L
        '{"quantity": -3}'                    | -3L
        '{"quantity": "1"}'                   | null
        '{"quantity": 2.5}'                   | null
        '{"quantity": 1.0}'                   | null
        '{"quantity": 1e0}'                   | null
        '{"quantity": null}'                  | null
        '{}'                                  | null
        '{"quantity": 12345678901234567890}'  | null
    }
}
