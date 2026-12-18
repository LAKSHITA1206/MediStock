package model;

import database.DBConnection;
import utils.MediStockException;
import utils.ValidationUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a pharmaceutical supplier and encapsulates supplier management operations
 * against the MySQL 'Suppliers' table.
 */
public class Supplier {
    private int supplierId;
    private String supplierName;
    private String contactNumber;
    private String email;
    private String address;

    public Supplier() {
    }

    public Supplier(int supplierId, String supplierName, String contactNumber, String email, String address) {
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.contactNumber = contactNumber;
        this.email = email;
        this.address = address;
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

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    @Override
    public String toString() {
        return supplierName != null ? supplierName + " (ID: " + supplierId + ")" : "Supplier #" + supplierId;
    }

    /**
     * Validates supplier fields prior to saving or updating.
     */
    public void validate() throws MediStockException {
        this.supplierName = ValidationUtils.requireNonEmpty(supplierName, "Supplier Name");
        this.contactNumber = ValidationUtils.validatePhone(contactNumber);
        this.email = ValidationUtils.validateEmail(email);
        this.address = ValidationUtils.requireNonEmpty(address, "Address");
    }

    /**
     * Inserts a new supplier record into MySQL and populates its generated supplierId.
     */
    public static Supplier addSupplier(Supplier supplier) throws MediStockException {
        if (supplier == null) {
            throw new MediStockException("Supplier details cannot be empty.");
        }
        supplier.validate();

        String sql = "INSERT INTO Suppliers (supplier_name, contact_number, email, address) VALUES (?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, supplier.getSupplierName());
            ps.setString(2, supplier.getContactNumber());
            ps.setString(3, supplier.getEmail());
            ps.setString(4, supplier.getAddress());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    supplier.setSupplierId(keys.getInt(1));
                }
            }
            return supplier;
        } catch (SQLException e) {
            throw translateSupplierSqlError(e, "adding supplier");
        }
    }

    /**
     * Updates an existing supplier record in MySQL.
     */
    public static void updateSupplier(Supplier supplier) throws MediStockException {
        if (supplier == null || supplier.getSupplierId() <= 0) {
            throw new MediStockException("Please select a valid supplier to update.");
        }
        supplier.validate();

        String sql = "UPDATE Suppliers SET supplier_name = ?, contact_number = ?, email = ?, address = ? WHERE supplier_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, supplier.getSupplierName());
            ps.setString(2, supplier.getContactNumber());
            ps.setString(3, supplier.getEmail());
            ps.setString(4, supplier.getAddress());
            ps.setInt(5, supplier.getSupplierId());

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new MediStockException("Supplier ID " + supplier.getSupplierId() + " was not found.");
            }
        } catch (SQLException e) {
            throw translateSupplierSqlError(e, "updating supplier");
        }
    }

    /**
     * Deletes a supplier only if no existing medicines reference it.
     */
    public static void deleteSupplier(int supplierId) throws MediStockException {
        if (supplierId <= 0) {
            throw new MediStockException("Invalid supplier ID selected.");
        }

        String checkSql = "SELECT COUNT(*) FROM Medicines WHERE supplier_id = ?";
        String deleteSql = "DELETE FROM Suppliers WHERE supplier_id = ?";

        try (Connection conn = DBConnection.getConnection()) {
            try (PreparedStatement checkPs = conn.prepareStatement(checkSql)) {
                checkPs.setInt(1, supplierId);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        int count = rs.getInt(1);
                        throw new MediStockException(
                                "Cannot delete this supplier because " + count + " medicine(s) in inventory still reference it.\n"
                                + "Reassign or remove those medicines before deleting the supplier.");
                    }
                }
            }

            try (PreparedStatement deletePs = conn.prepareStatement(deleteSql)) {
                deletePs.setInt(1, supplierId);
                int affected = deletePs.executeUpdate();
                if (affected == 0) {
                    throw new MediStockException("Supplier ID " + supplierId + " no longer exists.");
                }
            }
        } catch (SQLException e) {
            throw translateSupplierSqlError(e, "deleting supplier");
        }
    }

    /**
     * Fetches all suppliers sorted alphabetically by supplier name.
     */
    public static List<Supplier> getAllSuppliers() throws MediStockException {
        List<Supplier> list = new ArrayList<>();
        String sql = "SELECT supplier_id, supplier_name, contact_number, email, address FROM Suppliers ORDER BY supplier_name ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new MediStockException("Unable to load suppliers from database.", e);
        }
    }

    /**
     * Fetches a single supplier by its primary key.
     */
    public static Supplier getSupplierById(int supplierId) throws MediStockException {
        String sql = "SELECT supplier_id, supplier_name, contact_number, email, address FROM Suppliers WHERE supplier_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, supplierId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new MediStockException("Unable to retrieve supplier details.", e);
        }
    }

    /**
     * Searches suppliers by name, email, or contact number.
     */
    public static List<Supplier> searchSuppliers(String keyword) throws MediStockException {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAllSuppliers();
        }
        List<Supplier> list = new ArrayList<>();
        String pattern = "%" + keyword.trim() + "%";
        String sql = "SELECT supplier_id, supplier_name, contact_number, email, address "
                + "FROM Suppliers "
                + "WHERE supplier_name LIKE ? OR email LIKE ? OR contact_number LIKE ? "
                + "ORDER BY supplier_name ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new MediStockException("Unable to search suppliers.", e);
        }
    }

    private static Supplier mapRow(ResultSet rs) throws SQLException {
        return new Supplier(
                rs.getInt("supplier_id"),
                rs.getString("supplier_name"),
                rs.getString("contact_number"),
                rs.getString("email"),
                rs.getString("address")
        );
    }

    private static MediStockException translateSupplierSqlError(SQLException e, String action) {
        if (e.getErrorCode() == 1062) {
            return new MediStockException("A supplier with that email address already exists. Email must be unique.", e);
        }
        if (e.getErrorCode() == 1451) {
            return new MediStockException("This supplier is still referenced by medicines in inventory and cannot be deleted.", e);
        }
        return new MediStockException("Database error while " + action + ". Please verify your input and try again.", e);
    }
}
