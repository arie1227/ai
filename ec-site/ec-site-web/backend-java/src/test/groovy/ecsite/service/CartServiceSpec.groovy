package ecsite.service

import ecsite.model.CartItem
import ecsite.model.Product
import spock.lang.Specification

class CartServiceSpec extends Specification {

    def "購入できない理由を判定する"() {
        expect:
        CartService.itemProblem(new Product(isPublished: published, stockQuantity: stock), qty) == expected

        where:
        published | stock | qty | expected
        true      | 5     | 5   | null
        false     | 0     | 1   | CartService.PROBLEM_UNPUBLISHED      // 非公開が最優先
        true      | 0     | 1   | CartService.PROBLEM_OUT_OF_STOCK
        true      | 2     | 3   | CartService.PROBLEM_INSUFFICIENT_STOCK
    }

    def "カートの表示内容を組み立てる"() {
        given:
        def items = [
                new CartItem(id: 1, quantity: 2, product: new Product(id: 10, name: 'A', price: 1000, isPublished: true, stockQuantity: 5)),
                new CartItem(id: 2, quantity: 3, product: new Product(id: 11, name: 'B', price: 500, isPublished: true, stockQuantity: 1)),
        ]

        when:
        def view = CartService.buildCartView(items)

        then:
        view.totalQuantity() == 5
        view.subtotalAmount() == 3500
        !view.purchasable()
        view.items()[0].problem() == null
        view.items()[0].stockQuantity() == null
        view.items()[1].problem() == CartService.PROBLEM_INSUFFICIENT_STOCK
        view.items()[1].stockQuantity() == 1
    }

    def "問題のない商品だけのカートは購入できる"() {
        given:
        def items = [new CartItem(id: 1, quantity: 1, product: new Product(id: 10, name: 'A', price: 100, isPublished: true, stockQuantity: 1))]

        expect:
        CartService.buildCartView(items).purchasable()
    }

    def "空のカートは購入できず、items は null ではなく空配列"() {
        when:
        def view = CartService.buildCartView([])

        then:
        !view.purchasable()
        view.items() != null
        view.items().isEmpty()
    }
}
