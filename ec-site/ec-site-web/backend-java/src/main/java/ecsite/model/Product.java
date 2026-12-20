package ecsite.model;

public class Product {
    public Long id;
    public Long categoryId;
    public String name;
    public String description;
    public int price;
    public int stockQuantity;
    public String imageUrl;
    public boolean isPublished;
    public int version;
    /** 詳細取得時のみ設定する（categories との結合）。 */
    public String categoryName;
}
