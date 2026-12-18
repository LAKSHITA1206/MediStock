package model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Concrete Medicine entity extending Product with pharmaceutical-specific attributes
 * such as dosage form (medicineType), batchNumber, and supplier linkage.
 */
public class Medicine extends Product {
    private String medicineType;
    private String batchNumber;
    private int supplierId;
    private String supplierName; // Transient display field populated via SQL JOINs

    /**
     * Default constructor.
     */
    public Medicine() {
        super();
    }

    /**
     * Full constructor for Medicine without transient supplierName.
     */
    public Medicine(int productId, String name, String manufacturer, String category,
                    double price, int quantity, LocalDate expiryDate,
                    String medicineType, String batchNumber, int supplierId) {
        super(productId, name, manufacturer, category, price, quantity, expiryDate);
        this.medicineType = medicineType;
        this.batchNumber = batchNumber;
        this.supplierId = supplierId;
    }

    /**
     * Full constructor for Medicine including transient supplierName.
     */
    public Medicine(int productId, String name, String manufacturer, String category,
                    double price, int quantity, LocalDate expiryDate,
                    String medicineType, String batchNumber, int supplierId, String supplierName) {
        this(productId, name, manufacturer, category, price, quantity, expiryDate,
             medicineType, batchNumber, supplierId);
        this.supplierName = supplierName;
    }

    public String getMedicineType() {
        return medicineType;
    }

    public void setMedicineType(String medicineType) {
        this.medicineType = medicineType;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public void setBatchNumber(String batchNumber) {
        this.batchNumber = batchNumber;
    }

    public int getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(int supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    @Override
    public String getProductType() {
        return medicineType != null ? medicineType : "Medicine";
    }

    @Override
    public String getDisplaySummary() {
        return String.format("%s [%s] - Batch: %s | Qty: %d | Exp: %s",
                getName(), getProductType(), batchNumber, getQuantity(),
                getExpiryDate() != null ? getExpiryDate().toString() : "N/A");
    }

    @Override
    public boolean isExpired() {
        return getExpiryDate() != null && getExpiryDate().isBefore(LocalDate.now());
    }

    /**
     * Checks if the medicine expires within the specified number of days from today
     * (inclusive of today, excluding already expired items).
     *
     * @param days number of days ahead to check
     * @return true if expiring between today and today + days
     */
    public boolean isExpiringWithinDays(int days) {
        if (getExpiryDate() == null || isExpired()) {
            return false;
        }
        long remaining = daysUntilExpiry();
        return remaining >= 0 && remaining <= days;
    }

    /**
     * Calculates days remaining until expiry relative to current date.
     * Negative values indicate days elapsed since expiry.
     *
     * @return days until expiry
     */
    public long daysUntilExpiry() {
        if (getExpiryDate() == null) {
            return Long.MAX_VALUE;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), getExpiryDate());
    }

    /**
     * Checks whether the current stock is at or below the low-stock threshold.
     *
     * @param threshold configured low-stock threshold
     * @return true if quantity <= threshold
     */
    public boolean isLowStock(int threshold) {
        return getQuantity() <= threshold;
    }

    @Override
    public String toString() {
        return String.format("#%d - %s (%s, Batch %s)",
                getProductId(), getName(), getProductType(), batchNumber);
    }
}
