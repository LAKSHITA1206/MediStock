package model;

import database.DBConnection;
import utils.MediStockException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a stock movement event (PURCHASE, SALE, or ADJUSTMENT) and manages
 * persistence and history queries against the 'StockTransactions' table.
 */
public class StockTransaction {
    public static final String TYPE_PURCHASE = "PURCHASE";
    public static final String TYPE_SALE = "SALE";
    public static final String TYPE_ADJUSTMENT = "ADJUSTMENT";

    private int transactionId;
    private int medicineId;
    private String medicineName; // Transient display field from JOIN
    private String transactionType;
    private int quantity;
    private LocalDateTime transactionDate;
    private String notes;

    public StockTransaction() {
    }

    public StockTransaction(int transactionId, int medicineId, String transactionType,
                            int quantity, LocalDateTime transactionDate, String notes) {
        this.transactionId = transactionId;
        this.medicineId = medicineId;
        this.transactionType = transactionType;
        this.quantity = quantity;
        this.transactionDate = transactionDate;
        this.notes = notes;
    }

    public StockTransaction(int transactionId, int medicineId, String medicineName,
                            String transactionType, int quantity, LocalDateTime transactionDate, String notes) {
        this(transactionId, medicineId, transactionType, quantity, transactionDate, notes);
        this.medicineName = medicineName;
    }

    public int getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(int transactionId) {
        this.transactionId = transactionId;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(int medicineId) {
        this.medicineId = medicineId;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public void setMedicineName(String medicineName) {
        this.medicineName = medicineName;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Transaction quantity must be positive.");
        }
        this.quantity = quantity;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDateTime transactionDate) {
        this.transactionDate = transactionDate;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    /**
     * Records a stock transaction using an existing JDBC Connection (to participate in atomic DB transactions).
     */
    public static int recordTransaction(Connection conn, int medicineId, String type,
                                        int quantity, String notes) throws SQLException {
        String sql = "INSERT INTO StockTransactions (medicine_id, transaction_type, quantity, transaction_date, notes) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, medicineId);
            ps.setString(2, type);
            ps.setInt(3, quantity);
            ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            ps.setString(5, notes != null ? notes.trim() : "");
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return -1;
    }

    /**
     * Records a stock purchase transaction standalone.
     */
    public static void recordPurchase(int medicineId, int quantity, String notes) throws MediStockException {
        recordStandalone(medicineId, TYPE_PURCHASE, quantity, notes);
    }

    /**
     * Records a stock sale/reduction transaction standalone.
     */
    public static void recordSale(int medicineId, int quantity, String notes) throws MediStockException {
        recordStandalone(medicineId, TYPE_SALE, quantity, notes);
    }

    private static void recordStandalone(int medicineId, String type, int quantity, String notes)
            throws MediStockException {
        if (quantity <= 0) {
            throw new MediStockException("Transaction quantity must be greater than zero.");
        }
        try (Connection conn = DBConnection.getConnection()) {
            recordTransaction(conn, medicineId, type, quantity, notes);
        } catch (SQLException e) {
            throw new MediStockException("Failed to record stock transaction in database.", e);
        }
    }

    /**
     * Retrieves full transaction history ordered newest first.
     */
    public static List<StockTransaction> getAllTransactions() throws MediStockException {
        return getTransactions(null, null);
    }

    /**
     * Retrieves the most recent N stock transactions for the dashboard feed.
     */
    public static List<StockTransaction> getRecentTransactions(int limit) throws MediStockException {
        List<StockTransaction> list = new ArrayList<>();
        String sql = "SELECT t.transaction_id, t.medicine_id, m.name AS medicine_name, "
                + "t.transaction_type, t.quantity, t.transaction_date, t.notes "
                + "FROM StockTransactions t "
                + "INNER JOIN Medicines m ON t.medicine_id = m.medicine_id "
                + "ORDER BY t.transaction_date DESC, t.transaction_id DESC "
                + "LIMIT ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new MediStockException("Unable to load recent stock transactions.", e);
        }
    }

    /**
     * Retrieves stock transactions filtered optionally by transaction type and/or medicine keyword.
     */
    public static List<StockTransaction> getTransactions(String typeFilter, String searchKeyword)
            throws MediStockException {
        List<StockTransaction> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT t.transaction_id, t.medicine_id, m.name AS medicine_name, "
                + "t.transaction_type, t.quantity, t.transaction_date, t.notes "
                + "FROM StockTransactions t "
                + "INNER JOIN Medicines m ON t.medicine_id = m.medicine_id WHERE 1=1 ");

        List<Object> params = new ArrayList<>();
        if (typeFilter != null && !typeFilter.trim().isEmpty() && !"ALL".equalsIgnoreCase(typeFilter.trim())) {
            sql.append("AND t.transaction_type = ? ");
            params.add(typeFilter.trim().toUpperCase());
        }
        if (searchKeyword != null && !searchKeyword.trim().isEmpty()) {
            sql.append("AND (m.name LIKE ? OR CAST(t.medicine_id AS CHAR) = ? OR t.notes LIKE ?) ");
            String pattern = "%" + searchKeyword.trim() + "%";
            params.add(pattern);
            params.add(searchKeyword.trim());
            params.add(pattern);
        }
        sql.append("ORDER BY t.transaction_date DESC, t.transaction_id DESC");

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new MediStockException("Unable to load stock transaction history.", e);
        }
    }

    private static StockTransaction mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("transaction_date");
        return new StockTransaction(
                rs.getInt("transaction_id"),
                rs.getInt("medicine_id"),
                rs.getString("medicine_name"),
                rs.getString("transaction_type"),
                rs.getInt("quantity"),
                ts != null ? ts.toLocalDateTime() : null,
                rs.getString("notes")
        );
    }

    @Override
    public String toString() {
        return String.format("[%s] Med#%d (%s) x%d on %s",
                transactionType, medicineId, medicineName, quantity, transactionDate);
    }
}
