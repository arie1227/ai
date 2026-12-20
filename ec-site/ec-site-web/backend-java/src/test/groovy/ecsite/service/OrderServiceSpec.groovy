package ecsite.service

import spock.lang.Specification

class OrderServiceSpec extends Specification {

    def "送料は商品合計が5,000円以上なら無料"() {
        expect:
        OrderService.shippingFee(subtotal) == fee

        where:
        subtotal | fee
        0        | 500
        4999     | 500
        5000     | 0
        12000    | 0
    }
}
