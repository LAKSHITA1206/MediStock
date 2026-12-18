package model;

import java.time.LocalDate;

/**
 * Abstract base class representing a general inventory product in MediStock.
 * Encapsulates common attributes and enforces product-specific summary and type behaviors.
 */
public abstract class Product {
    private int productId;
    private String name;
    private String manufacturer;
    private String category;
    private double price;
    private int quantity;
    private LocalDate expiryDate;

    /**
     * Default constructor.
     */
    public Product() {
    }

    /**
     * Parameterized constructor for creating a Product instance.
     *
     * @param productId    unique product identifier
     * @param name         product name
     * @param manufacturer manufacturer name
     * @param category     product category
     * @param price        unit price
     * @param quantity     available stock quantity
     * @param expiryDate   product expiry date
     */
    public Product(int productId, String name, String manufacturer, String category,
                   double price, int quantity, LocalDate expiryDate) {
        this.productId = productId;
        this.name = name;
        this.manufacturer = manufacturer;
        this.category = category;
        this.price = price;
        this.quantity = quantity;
        this.expiryDate = expiryDate;
    }

    public int getProductId() {
        return productId;
    }

    public void setProductId(int productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        if (price < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }
        this.price = price;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative.");
        }
        this.quantity = quantity;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    /**
     * Calculates total inventory monetary value for this product.
     *
     * @return price multiplied by quantity
     */
    public double calculateTotalValue() {
        return price * quantity;
    }

    /**
     * Returns the specific type classification of the product.
     *
     * @return product type string
     */
    public abstract String getProductType();

    /**
     * Returns a formatted summary describing this product.
     *
     * @return display summary string
     */
    public abstract String getDisplaySummary();

    /**
     * Determines whether the product has passed its expiry date.
     *
     * @return true if expired, false otherwise
     */
    public abstract boolean isExpired();
}
