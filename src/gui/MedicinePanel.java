package gui;

import manager.AlertManager;
import manager.InventoryManager;
import model.Medicine;
import model.Supplier;
import utils.MediStockException;
import utils.ValidationUtils;

import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays the live Medicine Inventory table with partial-name/ID search,
 * category filtering, row status highlighting, view details, edit, and delete actions.
 */
public class MedicinePanel extends JPanel {
    private static final String[] MEDICINE_TYPES = {
            "Tablet", "Capsule", "Syrup", "Injection", "Ointment", "Drops", "Inhaler", "Powder", "Gel"
    };

    private final InventoryManager inventoryManager;
    private final AlertManager alertManager;
    private final Runnable onDataChanged;

    private JTextField searchField;
    private JComboBox<String> categoryCombo;
    private DefaultTableModel tableModel;
    private JTable medicineTable;
    private JLabel statusCountLabel;

    private List<Medicine> currentMedicines = new ArrayList<>();

    public MedicinePanel(InventoryManager inventoryManager, AlertManager alertManager, Runnable onDataChanged) {
        this.inventoryManager = inventoryManager;
        this.alertManager = alertManager;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        // Top Filter & Action Toolbar
        Theme.RoundedPanel toolbar = new Theme.RoundedPanel(14, Color.WHITE, Theme.BORDER_SUBTLE, true);
        toolbar.setLayout(new BorderLayout(12, 10));
        toolbar.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel filterGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filterGroup.setOpaque(false);

        JLabel searchLbl = new JLabel("Search:");
        searchLbl.setFont(Theme.FONT_BODY_BOLD);
        searchLbl.setForeground(Theme.TEXT_PRIMARY);
        filterGroup.add(searchLbl);

        searchField = Theme.createTextField(20);
        searchField.setToolTipText("Search by medicine name, ID, or batch number");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { performSearch(); }
            @Override
            public void removeUpdate(DocumentEvent e) { performSearch(); }
            @Override
            public void changedUpdate(DocumentEvent e) { performSearch(); }
        });
        filterGroup.add(searchField);

        JLabel catLbl = new JLabel("Category:");
        catLbl.setFont(Theme.FONT_BODY_BOLD);
        catLbl.setForeground(Theme.TEXT_PRIMARY);
        filterGroup.add(catLbl);

        categoryCombo = Theme.createComboBox(new JComboBox<>(new String[]{"All Categories"}));
        categoryCombo.setPreferredSize(new Dimension(175, 38));
        categoryCombo.addActionListener(e -> performSearch());
        filterGroup.add(categoryCombo);

        Theme.AnimatedButton clearBtn = Theme.AnimatedButton.subtle("Clear");
        clearBtn.addActionListener(e -> {
            searchField.setText("");
            if (categoryCombo.getItemCount() > 0) {
                categoryCombo.setSelectedIndex(0);
            }
            performSearch();
        });
        filterGroup.add(clearBtn);

        toolbar.add(filterGroup, BorderLayout.WEST);

        JPanel actionGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionGroup.setOpaque(false);

        Theme.AnimatedButton viewBtn = Theme.AnimatedButton.subtle("View Details");
        viewBtn.addActionListener(e -> viewSelectedMedicine());
        actionGroup.add(viewBtn);

        Theme.AnimatedButton editBtn = Theme.AnimatedButton.secondary("Update");
        editBtn.addActionListener(e -> editSelectedMedicine());
        actionGroup.add(editBtn);

        Theme.AnimatedButton deleteBtn = Theme.AnimatedButton.danger("Delete");
        deleteBtn.addActionListener(e -> deleteSelectedMedicine());
        actionGroup.add(deleteBtn);

        Theme.AnimatedButton refreshBtn = Theme.AnimatedButton.primary("Refresh");
        refreshBtn.addActionListener(e -> {
            refreshData();
            Theme.showToast(this, "Medicine inventory refreshed.", Theme.PRIMARY_TEAL);
        });
        actionGroup.add(refreshBtn);

        toolbar.add(actionGroup, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        // Main Inventory Table Card
        Theme.RoundedPanel tableCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel legendBar = new JPanel(new BorderLayout());
        legendBar.setOpaque(false);
        statusCountLabel = new JLabel("Loading inventory...");
        statusCountLabel.setFont(Theme.FONT_BODY_BOLD);
        statusCountLabel.setForeground(Theme.TEXT_SECONDARY);
        legendBar.add(statusCountLabel, BorderLayout.WEST);

        JLabel legendLabel = new JLabel("Red = Expired   |   Orange = Low Stock (<= " + alertManager.getLowStockThreshold() + ")");
        legendLabel.setFont(Theme.FONT_SMALL);
        legendLabel.setForeground(Theme.TEXT_SECONDARY);
        legendBar.add(legendLabel, BorderLayout.EAST);
        tableCard.add(legendBar, BorderLayout.NORTH);

        String[] cols = {
                "ID", "Medicine Name", "Type", "Category", "Manufacturer",
                "Batch #", "Price ($)", "Qty", "Expiry Date", "Supplier", "Status"
        };
        tableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        medicineTable = new JTable(tableModel);
        medicineTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scrollPane = new JScrollPane(medicineTable);
        Theme.styleTable(medicineTable, scrollPane);
        medicineTable.setDefaultRenderer(Object.class, new InventoryStatusRenderer());

        int[] widths = {45, 165, 80, 110, 120, 105, 78, 55, 100, 155, 115};
        for (int i = 0; i < widths.length; i++) {
            medicineTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        tableCard.add(scrollPane, BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);
    }

    /**
     * Reloads categories and full table records from MySQL.
     */
    public void refreshData() {
        try {
            Object selectedCat = categoryCombo.getSelectedItem();
            List<String> categories = inventoryManager.getAllCategories();
            categoryCombo.removeAllItems();
            categoryCombo.addItem("All Categories");
            for (String cat : categories) {
                categoryCombo.addItem(cat);
            }
            if (selectedCat != null) {
                categoryCombo.setSelectedItem(selectedCat);
            }
            performSearch();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Inventory Load Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void performSearch() {
        String keyword = searchField != null ? searchField.getText() : "";
        String cat = categoryCombo != null && categoryCombo.getSelectedItem() != null
                ? categoryCombo.getSelectedItem().toString()
                : "All Categories";
        try {
            currentMedicines = inventoryManager.searchMedicines(keyword, cat);
            populateTable(currentMedicines);
        } catch (Exception ex) {
            statusCountLabel.setText("Unable to load medicines: " + ex.getMessage());
        }
    }

    private void populateTable(List<Medicine> medicines) {
        tableModel.setRowCount(0);
        int threshold = alertManager.getLowStockThreshold();
        for (Medicine m : medicines) {
            String status = resolveStatusText(m, threshold);
            tableModel.addRow(new Object[]{
                    m.getProductId(),
                    m.getName(),
                    m.getMedicineType(),
                    m.getCategory(),
                    m.getManufacturer(),
                    m.getBatchNumber(),
                    String.format("%.2f", m.getPrice()),
                    m.getQuantity(),
                    m.getExpiryDate() != null ? m.getExpiryDate().toString() : "",
                    m.getSupplierName() != null ? m.getSupplierName() : ("Supplier #" + m.getSupplierId()),
                    status
            });
        }
        statusCountLabel.setText("Showing " + medicines.size() + " medicine record(s)");
    }

    private String resolveStatusText(Medicine m, int threshold) {
        if (m.isExpired()) {
            return "EXPIRED";
        }
        if (m.getQuantity() == 0) {
            return "OUT OF STOCK";
        }
        if (m.isLowStock(threshold)) {
            return "LOW STOCK";
        }
        if (m.isExpiringWithinDays(30)) {
            return "EXPIRING SOON";
        }
        return "HEALTHY";
    }

    private Medicine getSelectedMedicine() {
        int viewRow = medicineTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this,
                    "Please select a medicine row from the table first.",
                    "No Selection",
                    JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        int modelRow = medicineTable.convertRowIndexToModel(viewRow);
        int medId = Integer.parseInt(tableModel.getValueAt(modelRow, 0).toString());
        for (Medicine m : currentMedicines) {
            if (m.getProductId() == medId) {
                return m;
            }
        }
        return null;
    }

    private void viewSelectedMedicine() {
        Medicine m = getSelectedMedicine();
        if (m == null) return;

        long days = m.daysUntilExpiry();
        String expiryInfo = days < 0
                ? "Expired " + Math.abs(days) + " day(s) ago"
                : days + " day(s) remaining";

        String details = String.format(
                "Medicine ID: %d\n" +
                "Name: %s\n" +
                "Type: %s\n" +
                "Category: %s\n" +
                "Manufacturer: %s\n" +
                "Batch Number: %s\n" +
                "Unit Price: $%.2f\n" +
                "Quantity in Stock: %d units\n" +
                "Total Stock Value: $%.2f\n" +
                "Expiry Date: %s (%s)\n" +
                "Supplier: %s (ID: %d)\n" +
                "Summary: %s",
                m.getProductId(), m.getName(), m.getMedicineType(), m.getCategory(),
                m.getManufacturer(), m.getBatchNumber(), m.getPrice(), m.getQuantity(),
                m.calculateTotalValue(), m.getExpiryDate(), expiryInfo,
                m.getSupplierName(), m.getSupplierId(), m.getDisplaySummary()
        );
        JOptionPane.showMessageDialog(this, details, "Medicine Details - #" + m.getProductId(), JOptionPane.INFORMATION_MESSAGE);
    }

    private void editSelectedMedicine() {
        Medicine selected = getSelectedMedicine();
        if (selected == null) return;

        List<Supplier> suppliers;
        try {
            suppliers = inventoryManager.getAllSuppliers();
            if (suppliers.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "No suppliers found. Please add a supplier first.",
                        "Missing Suppliers",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Update Medicine #" + selected.getProductId(), true);
        dialog.setLayout(new BorderLayout(0, 12));
        dialog.getContentPane().setBackground(Color.WHITE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(new EmptyBorder(18, 22, 10, 22));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField nameField = Theme.createTextField(20);
        nameField.setText(selected.getName());
        JTextField mfgField = Theme.createTextField(20);
        mfgField.setText(selected.getManufacturer());
        JTextField catField = Theme.createTextField(20);
        catField.setText(selected.getCategory());
        JComboBox<String> typeBox = Theme.createComboBox(new JComboBox<>(MEDICINE_TYPES));
        typeBox.setSelectedItem(selected.getMedicineType());
        JTextField priceField = Theme.createTextField(20);
        priceField.setText(String.format("%.2f", selected.getPrice()));
        JTextField batchField = Theme.createTextField(20);
        batchField.setText(selected.getBatchNumber());
        JTextField expiryField = Theme.createTextField(20);
        expiryField.setText(selected.getExpiryDate() != null ? selected.getExpiryDate().toString() : "");

        JComboBox<Supplier> supplierBox = Theme.createComboBox(new JComboBox<>());
        for (Supplier s : suppliers) {
            supplierBox.addItem(s);
            if (s.getSupplierId() == selected.getSupplierId()) {
                supplierBox.setSelectedItem(s);
            }
        }

        addRow(form, gbc, 0, "Medicine Name:", nameField);
        addRow(form, gbc, 1, "Manufacturer:", mfgField);
        addRow(form, gbc, 2, "Category:", catField);
        addRow(form, gbc, 3, "Medicine Type:", typeBox);
        addRow(form, gbc, 4, "Unit Price ($):", priceField);
        addRow(form, gbc, 5, "Batch Number:", batchField);
        addRow(form, gbc, 6, "Expiry (YYYY-MM-DD):", expiryField);
        addRow(form, gbc, 7, "Supplier:", supplierBox);

        JPanel noteBanner = new JPanel(new FlowLayout(FlowLayout.LEFT));
        noteBanner.setBackground(Theme.BG_SUBTLE);
        noteBanner.setBorder(new EmptyBorder(4, 22, 4, 22));
        JLabel stockNote = new JLabel("Current Quantity: " + selected.getQuantity() + " units (use Stock Transactions to adjust quantity).");
        stockNote.setFont(Theme.FONT_SMALL);
        stockNote.setForeground(Theme.TEXT_SECONDARY);
        noteBanner.add(stockNote);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        buttons.setBackground(Color.WHITE);
        Theme.AnimatedButton cancelBtn = Theme.AnimatedButton.subtle("Cancel");
        cancelBtn.addActionListener(e -> dialog.dispose());

        Theme.AnimatedButton saveBtn = Theme.AnimatedButton.primary("Save Changes");
        saveBtn.addActionListener(e -> {
            try {
                String name = ValidationUtils.requireNonEmpty(nameField.getText(), "Medicine Name");
                String mfg = ValidationUtils.requireNonEmpty(mfgField.getText(), "Manufacturer");
                String cat = ValidationUtils.requireNonEmpty(catField.getText(), "Category");
                String type = typeBox.getSelectedItem() != null ? typeBox.getSelectedItem().toString() : "Tablet";
                double price = ValidationUtils.parseValidPrice(priceField.getText(), "Unit Price");
                String batch = ValidationUtils.requireNonEmpty(batchField.getText(), "Batch Number");
                LocalDate expiry = ValidationUtils.parseStrictDate(expiryField.getText(), "Expiry Date");
                Supplier sup = (Supplier) supplierBox.getSelectedItem();
                if (sup == null) {
                    throw new MediStockException("Please select a supplier.");
                }

                Medicine updated = new Medicine(
                        selected.getProductId(),
                        name, mfg, cat, price, selected.getQuantity(),
                        expiry, type, batch, sup.getSupplierId()
                );
                inventoryManager.updateMedicine(updated);
                dialog.dispose();
                Theme.showToast(this, "Medicine '" + name + "' updated successfully.", Theme.PRIMARY_TEAL);
                if (onDataChanged != null) {
                    onDataChanged.run();
                } else {
                    refreshData();
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Validation / Update Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        buttons.add(cancelBtn);
        buttons.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        JPanel southPanel = new JPanel(new BorderLayout());
        southPanel.add(noteBanner, BorderLayout.NORTH);
        southPanel.add(buttons, BorderLayout.SOUTH);
        dialog.add(southPanel, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void deleteSelectedMedicine() {
        Medicine m = getSelectedMedicine();
        if (m == null) return;

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete '" + m.getName() + "' (Batch " + m.getBatchNumber() + ")?\n" +
                "Its associated stock transaction records will also be removed.",
                "Confirm Delete Medicine",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            inventoryManager.deleteMedicine(m.getProductId());
            Theme.showToast(this, "Deleted medicine '" + m.getName() + "'.", Theme.WARNING_ORANGE);
            if (onDataChanged != null) {
                onDataChanged.run();
            } else {
                refreshData();
            }
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Delete Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, Component comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        panel.add(Theme.createFieldLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(comp, gbc);
    }

    private class InventoryStatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
            lbl.setFont(column == 10 || column == 1 ? Theme.FONT_BODY_BOLD : Theme.FONT_BODY);

            String status = "";
            int modelRow = table.convertRowIndexToModel(row);
            Object statusObj = tableModel.getValueAt(modelRow, 10);
            if (statusObj != null) {
                status = statusObj.toString();
            }

            if (isSelected) {
                lbl.setBackground(Theme.TABLE_SELECTION);
                lbl.setForeground(Theme.TEXT_PRIMARY);
            } else if ("EXPIRED".equals(status)) {
                lbl.setBackground(Theme.DANGER_RED_SOFT);
                lbl.setForeground(column == 10 || column == 8 ? Theme.DANGER_RED : Theme.TEXT_PRIMARY);
            } else if ("LOW STOCK".equals(status) || "OUT OF STOCK".equals(status)) {
                lbl.setBackground(Theme.WARNING_ORANGE_SOFT);
                lbl.setForeground(column == 10 || column == 7 ? Theme.WARNING_ORANGE : Theme.TEXT_PRIMARY);
            } else {
                lbl.setBackground(row % 2 == 0 ? Color.WHITE : Theme.TABLE_STRIPE);
                if (column == 10) {
                    lbl.setForeground("EXPIRING SOON".equals(status) ? new Color(180, 83, 9) : Theme.SUCCESS_GREEN);
                } else {
                    lbl.setForeground(Theme.TEXT_PRIMARY);
                }
            }
            return lbl;
        }
    }
}
