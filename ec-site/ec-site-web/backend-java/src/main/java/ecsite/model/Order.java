package ecsite.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Order {
    public Long id;
    public String orderNumber;
    public Long userId;
    public String status;
    public String paymentMethod;
    public int subtotalAmount;
    public int shippingFee;
    public int totalAmount;
    public String shippingRecipientName;
    public String shippingPostalCode;
    public String shippingPrefecture;
    public String shippingCity;
    public String shippingAddressLine;
    public String shippingBuilding;
    public String shippingPhoneNumber;
    public LocalDateTime orderedAt;
    public List<OrderItem> items = new ArrayList<>();

    public static final String STATUS_ORDERED = "ORDERED";
}
