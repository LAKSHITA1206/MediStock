package manager;

import database.DBConnection;
import model.Medicine;
import model.StockTransaction;
import model.Supplier;
import utils.MediStockException;
import utils.ValidationUtils;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Coordinates all database-backed medicine inventory, stock transaction, and supplier operations.
 * Uses JDBC PreparedStatements and database transactions for data integrity.
 */
public class InventoryManager {

    /**
     * Adds a new medicine to MySQL. If initial quantity > 0, records an initial
     * PURCHASE transaction atomically within the same JDBC transaction.
     */
    public int addMedicine(Medicine medicine) throws MediStockException {
        validateMedicine(medicine, true);

        String insertMedSql =
                "INSERT INTO Medicines (name, manufacturer, category, price, quantity, " +
                "expiry_date, medicine_type, batch_number, supplier_id) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            int generatedId;
            try (PreparedStatement ps = conn.prepareStatement(insertMedSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, medicine.getName().trim());
                ps.setString(2, medicine.getManufacturer().trim());
                ps.setString(3, medicine.getCategory().trim());
                ps.setDouble(4, medicine.getPrice());
                ps.setInt(5, medicine.getQuantity());
                ps.setDate(6, Date.valueOf(medicine.getExpiryDate()));
                ps.setString(7, medicine.getMedicineType().trim());
                ps.setString(8, medicine.getBatchNumber().trim());
                ps.setInt(9, medicine.getSupplierId());
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        generatedId = keys.getInt(1);
                        medicine.setProductId(generatedId);
                    } else {
                        throw new SQLException("Failed to retrieve generated medicine ID.");
                    }
                }
            }

            if (medicine.getQuantity() > 0) {
                StockTransaction.recordTransaction(
                        conn,
                        generatedId,
                        StockTransaction.TYPE_PURCHASE,
                        medicine.getQuantity(),
                        "Initial stock on medicine registration (Batch " + medicine.getBatchNumber().trim() + ")"
                );
            }

            conn.commit();
            return generatedId;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw translateSqlException(ex, "adding medicine");
        } finally {
            closeQuietly(conn);
        }
    }

    /**
     * Updates an existing medicine's metadata (name, manufacturer, category, price,
     * expiry date, type, batch number, and supplier). Stock quantity changes are
     * handled via increaseStock/decreaseStock/adjustStock to preserve audit history.
     */
    public void updateMedicine(Medicine medicine) throws MediStockException {
        if (medicine == null || medicine.getProductId() <= 0) {
            throw new MediStockException("Please select a valid medicine record to update.");
        }
        validateMedicine(medicine, false);

        String sql =
                "UPDATE Medicines SET name = ?, manufacturer = ?, category = ?, price = ?, " +
                "expiry_date = ?, medicine_type = ?, batch_number = ?, supplier_id = ? " +
                "WHERE medicine_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, medicine.getName().trim());
            ps.setString(2, medicine.getManufacturer().trim());
            ps.setString(3, medicine.getCategory().trim());
            ps.setDouble(4, medicine.getPrice());
            ps.setDate(5, Date.valueOf(medicine.getExpiryDate()));
            ps.setString(6, medicine.getMedicineType().trim());
            ps.setString(7, medicine.getBatchNumber().trim());
            ps.setInt(8, medicine.getSupplierId());
            ps.setInt(9, medicine.getProductId());

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new MediStockException("Medicine ID " + medicine.getProductId() + " was not found.");
            }
        } catch (SQLException ex) {
            throw translateSqlException(ex, "updating medicine");
        }
    }

    /**
     * Increases stock quantity and records a PURCHASE (or ADJUSTMENT) transaction atomically.
     */
    public void increaseStock(int medicineId, int qty, String transactionType, String notes) throws MediStockException {
        if (qty <= 0) {
            throw new MediStockException("Stock addition quantity must be greater than 0.");
        }
        String type = StockTransaction.TYPE_ADJUSTMENT.equalsIgnoreCase(transactionType)
                ? StockTransaction.TYPE_ADJUSTMENT
                : StockTransaction.TYPE_PURCHASE;

        String lockSql = "SELECT quantity, name FROM Medicines WHERE medicine_id = ? FOR UPDATE";
        String updateSql = "UPDATE Medicines SET quantity = quantity + ? WHERE medicine_id = ?";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement lockPs = conn.prepareStatement(lockSql)) {
                lockPs.setInt(1, medicineId);
                try (ResultSet rs = lockPs.executeQuery()) {
                    if (!rs.next()) {
                        throw new MediStockException("Medicine ID " + medicineId + " does not exist.");
                    }
                }
            }

            try (PreparedStatement updatePs = conn.prepareStatement(updateSql)) {
                updatePs.setInt(1, qty);
                updatePs.setInt(2, medicineId);
                updatePs.executeUpdate();
            }

            String finalNotes = (notes == null || notes.trim().isEmpty())
                    ? (StockTransaction.TYPE_ADJUSTMENT.equals(type) ? "Stock adjustment (+" + qty + " units)" : "Stock purchase")
                    : notes.trim();
            StockTransaction.recordTransaction(conn, medicineId, type, qty, finalNotes);

            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw translateSqlException(ex, "increasing stock");
        } catch (MediStockException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            closeQuietly(conn);
        }
    }

    /**
     * Decreases stock quantity and records a SALE (or ADJUSTMENT) transaction atomically.
     * Prevents stock quantity from ever becoming negative.
     */
    public void decreaseStock(int medicineId, int qty, String transactionType, String notes) throws MediStockException {
        if (qty <= 0) {
            throw new MediStockException("Stock reduction quantity must be greater than 0.");
        }
        String type = StockTransaction.TYPE_ADJUSTMENT.equalsIgnoreCase(transactionType)
                ? StockTransaction.TYPE_ADJUSTMENT
                : StockTransaction.TYPE_SALE;

        String lockSql = "SELECT quantity, name FROM Medicines WHERE medicine_id = ? FOR UPDATE";
        String updateSql = "UPDATE Medicines SET quantity = quantity - ? WHERE medicine_id = ?";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            int currentQty;
            String medName;
            try (PreparedStatement lockPs = conn.prepareStatement(lockSql)) {
                lockPs.setInt(1, medicineId);
                try (ResultSet rs = lockPs.executeQuery()) {
                    if (!rs.next()) {
                        throw new MediStockException("Medicine ID " + medicineId + " does not exist.");
                    }
                    currentQty = rs.getInt("quantity");
                    medName = rs.getString("name");
                }
            }

            if (qty > currentQty) {
                throw new MediStockException(
                        String.format("Insufficient stock for '%s'. Available: %d units, Requested: %d units.",
                                medName, currentQty, qty));
            }

            try (PreparedStatement updatePs = conn.prepareStatement(updateSql)) {
                updatePs.setInt(1, qty);
                updatePs.setInt(2, medicineId);
                updatePs.executeUpdate();
            }

            String finalNotes = (notes == null || notes.trim().isEmpty())
                    ? (StockTransaction.TYPE_ADJUSTMENT.equals(type) ? "Stock adjustment (-" + qty + " units)" : "Stock sale/dispense")
                    : notes.trim();
            StockTransaction.recordTransaction(conn, medicineId, type, qty, finalNotes);

            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw translateSqlException(ex, "reducing stock");
        } catch (MediStockException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            closeQuietly(conn);
        }
    }

    /**
     * Adjusts stock directly to a target non-negative quantity and records an ADJUSTMENT transaction.
     */
    public void adjustStockTo(int medicineId, int targetQuantity, String reason) throws MediStockException {
        if (targetQuantity < 0) {
            throw new MediStockException("Target stock quantity cannot be negative.");
        }
        String lockSql = "SELECT quantity, name FROM Medicines WHERE medicine_id = ? FOR UPDATE";
        String updateSql = "UPDATE Medicines SET quantity = ? WHERE medicine_id = ?";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            int currentQty;
            try (PreparedStatement lockPs = conn.prepareStatement(lockSql)) {
                lockPs.setInt(1, medicineId);
                try (ResultSet rs = lockPs.executeQuery()) {
                    if (!rs.next()) {
                        throw new MediStockException("Medicine ID " + medicineId + " does not exist.");
                    }
                    currentQty = rs.getInt("quantity");
                }
            }

            int delta = targetQuantity - currentQty;
            if (delta == 0) {
                throw new MediStockException("New quantity matches current stock (" + currentQty + "). No adjustment needed.");
            }

            try (PreparedStatement updatePs = conn.prepareStatement(updateSql)) {
                updatePs.setInt(1, targetQuantity);
                updatePs.setInt(2, medicineId);
                updatePs.executeUpdate();
            }

            String sign = delta > 0 ? "+" : "-";
            String note = String.format("Audit adjustment (%s%d units: %d -> %d)%s",
                    sign, Math.abs(delta), currentQty, targetQuantity,
                    (reason != null && !reason.trim().isEmpty()) ? " - " + reason.trim() : "");
            StockTransaction.recordTransaction(conn, medicineId, StockTransaction.TYPE_ADJUSTMENT, Math.abs(delta), note);

            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw translateSqlException(ex, "adjusting stock");
        } catch (MediStockException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            closeQuietly(conn);
        }
    }

    /**
     * Deletes a medicine record by ID. Associated StockTransactions cascade cleanly.
     */
    public void deleteMedicine(int medicineId) throws MediStockException {
        String sql = "DELETE FROM Medicines WHERE medicine_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, medicineId);
            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new MediStockException("Medicine ID " + medicineId + " was not found or already deleted.");
            }
        } catch (SQLException ex) {
            throw translateSqlException(ex, "deleting medicine");
        }
    }

    /**
     * Fetches all medicines ordered by ID ascending, joined with supplier names.
     */
    public List<Medicine> getAllMedicines() throws MediStockException {
        return searchMedicines("", "All Categories");
    }

    /**
     * Searches medicines using partial name, batch number, or ID match, plus optional category filter.
     */
    public List<Medicine> searchMedicines(String keyword, String category) throws MediStockException {
        StringBuilder sql = new StringBuilder(
                "SELECT m.medicine_id, m.name, m.manufacturer, m.category, m.price, m.quantity, " +
                "m.expiry_date, m.medicine_type, m.batch_number, m.supplier_id, s.supplier_name " +
                "FROM Medicines m " +
                "LEFT JOIN Suppliers s ON m.supplier_id = s.supplier_id " +
                "WHERE 1=1 "
        );

        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (LOWER(m.name) LIKE ? OR CAST(m.medicine_id AS CHAR) LIKE ? OR LOWER(m.batch_number) LIKE ?) ");
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        if (category != null && !category.trim().isEmpty() && !"All Categories".equalsIgnoreCase(category.trim())) {
            sql.append("AND LOWER(m.category) = ? ");
            params.add(category.trim().toLowerCase());
        }

        sql.append("ORDER BY m.medicine_id ASC");

        List<Medicine> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapMedicine(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw translateSqlException(ex, "searching medicines");
        }
    }

    /**
     * Fetches a single medicine by its primary ID.
     */
    public Medicine getMedicineById(int medicineId) throws MediStockException {
        String sql =
                "SELECT m.medicine_id, m.name, m.manufacturer, m.category, m.price, m.quantity, " +
                "m.expiry_date, m.medicine_type, m.batch_number, m.supplier_id, s.supplier_name " +
                "FROM Medicines m " +
                "LEFT JOIN Suppliers s ON m.supplier_id = s.supplier_id " +
                "WHERE m.medicine_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, medicineId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapMedicine(rs);
                }
            }
            return null;
        } catch (SQLException ex) {
            throw translateSqlException(ex, "fetching medicine details");
        }
    }

    /**
     * Checks whether the requested quantity is available in stock for a given medicine.
     */
    public boolean isStockAvailable(int medicineId, int requiredQuantity) throws MediStockException {
        if (requiredQuantity <= 0) {
            return true;
        }
        String sql = "SELECT quantity FROM Medicines WHERE medicine_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, medicineId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("quantity") >= requiredQuantity;
                }
                throw new MediStockException("Medicine ID " + medicineId + " was not found.");
            }
        } catch (SQLException ex) {
            throw translateSqlException(ex, "checking stock availability");
        }
    }

    /**
     * Returns distinct medicine categories stored in the database.
     */
    public List<String> getAllCategories() throws MediStockException {
        Set<String> categories = new LinkedHashSet<>();
        String sql = "SELECT DISTINCT category FROM Medicines ORDER BY category ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String cat = rs.getString("category");
                if (cat != null && !cat.trim().isEmpty()) {
                    categories.add(cat.trim());
                }
            }
        } catch (SQLException ex) {
            throw translateSqlException(ex, "loading categories");
        }
        return new ArrayList<>(categories);
    }

    // ------------------------------------------------------------------------
    // Supplier Management Delegation
    // ------------------------------------------------------------------------

    public Supplier addSupplier(Supplier supplier) throws MediStockException {
        return Supplier.addSupplier(supplier);
    }

    public void updateSupplier(Supplier supplier) throws MediStockException {
        Supplier.updateSupplier(supplier);
    }

    public void deleteSupplier(int supplierId) throws MediStockException {
        Supplier.deleteSupplier(supplierId);
    }

    public List<Supplier> getAllSuppliers() throws MediStockException {
        return Supplier.getAllSuppliers();
    }

    public List<Supplier> searchSuppliers(String keyword) throws MediStockException {
        return Supplier.searchSuppliers(keyword);
    }

    // ------------------------------------------------------------------------
    // Stock Transaction Delegation
    // ------------------------------------------------------------------------

    public List<StockTransaction> getAllTransactions() throws MediStockException {
        return StockTransaction.getAllTransactions();
    }

    public List<StockTransaction> getRecentTransactions(int limit) throws MediStockException {
        return StockTransaction.getRecentTransactions(limit);
    }

    public List<StockTransaction> getTransactions(String typeFilter, String searchKeyword) throws MediStockException {
        return StockTransaction.getTransactions(typeFilter, searchKeyword);
    }

    // ------------------------------------------------------------------------
    // Validation & Mapping Helpers
    // ------------------------------------------------------------------------

    private void validateMedicine(Medicine m, boolean isNewEntry) throws MediStockException {
        if (m == null) {
            throw new MediStockException("Medicine details cannot be empty.");
        }
        ValidationUtils.requireNonEmpty(m.getName(), "Medicine Name");
        ValidationUtils.requireNonEmpty(m.getManufacturer(), "Manufacturer");
        ValidationUtils.requireNonEmpty(m.getCategory(), "Category");
        ValidationUtils.requireNonEmpty(m.getMedicineType(), "Medicine Type");
        ValidationUtils.requireNonEmpty(m.getBatchNumber(), "Batch Number");

        if (m.getPrice() <= 0) {
            throw new MediStockException("Unit price must be greater than 0.");
        }
        if (m.getQuantity() < 0) {
            throw new MediStockException("Quantity cannot be negative.");
        }
        if (m.getExpiryDate() == null) {
            throw new MediStockException("Expiry date is required.");
        }
        if (isNewEntry && m.getExpiryDate().isBefore(LocalDate.now())) {
            throw new MediStockException("Cannot register a new medicine that is already expired.");
        }
        if (m.getSupplierId() <= 0) {
            throw new MediStockException("Please select a valid supplier.");
        }
    }

    private Medicine mapMedicine(ResultSet rs) throws SQLException {
        Date sqlDate = rs.getDate("expiry_date");
        return new Medicine(
                rs.getInt("medicine_id"),
                rs.getString("name"),
                rs.getString("manufacturer"),
                rs.getString("category"),
                rs.getDouble("price"),
                rs.getInt("quantity"),
                sqlDate != null ? sqlDate.toLocalDate() : null,
                rs.getString("medicine_type"),
                rs.getString("batch_number"),
                rs.getInt("supplier_id"),
                rs.getString("supplier_name")
        );
    }

    private MediStockException translateSqlException(SQLException ex, String operation) {
        if (ex instanceof SQLIntegrityConstraintViolationException || "23000".equals(ex.getSQLState())) {
            String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
            if (msg.contains("uq_medicine_batch")) {
                return new MediStockException(
                        "A medicine with this exact name and batch number already exists in inventory.", ex);
            }
            if (msg.contains("foreign key") || ex.getErrorCode() == 1451 || ex.getErrorCode() == 1452) {
                return new MediStockException(
                        "This record is referenced by other records or points to a missing supplier/medicine.", ex);
            }
            return new MediStockException("Duplicate or invalid data detected while " + operation + ".", ex);
        }

        String state = ex.getSQLState();
        String msg = ex.getMessage() != null ? ex.getMessage() : "";
        if ("08S01".equals(state) || "08001".equals(state) || msg.toLowerCase().contains("communications link failure")) {
            return new MediStockException(
                    "Unable to connect to MySQL Server. Please verify MySQL is running and credentials in db.properties are correct.", ex);
        }
        if ("28000".equals(state) || msg.toLowerCase().contains("access denied")) {
            return new MediStockException(
                    "MySQL authentication failed. Please verify the username and password in Database Settings.", ex);
        }
        if ("42000".equals(state) || msg.toLowerCase().contains("unknown database")) {
            return new MediStockException(
                    "Database 'medistock' was not found. Please run database/medistock.sql in MySQL first.", ex);
        }
        if (msg.contains("MySQL JDBC Driver")) {
            return new MediStockException(msg, ex);
        }
        return new MediStockException("Database error while " + operation + ". Please check your MySQL connection and inputs.", ex);
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
