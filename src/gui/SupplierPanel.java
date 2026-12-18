package gui;

import manager.InventoryManager;
import model.Supplier;
import utils.MediStockException;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages pharmaceutical suppliers (add, search, view, update, and safe delete).
 */
public class SupplierPanel extends JPanel {
    private final InventoryManager inventoryManager;
    private final Runnable onDataChanged;

    private JTextField searchField;
    private DefaultTableModel tableModel;
    private JTable supplierTable;

    private JLabel formModeLabel;
    private JTextField nameField;
    private JTextField phoneField;
    private JTextField emailField;
    private JTextField addressField;
    private int selectedSupplierId = -1;

    private List<Supplier> currentSuppliers = new ArrayList<>();

    public SupplierPanel(InventoryManager inventoryManager, Runnable onDataChanged) {
        this.inventoryManager = inventoryManager;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        // Left: Supplier directory table
        Theme.RoundedPanel listCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        listCard.setLayout(new BorderLayout(0, 12));
        listCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setOpaque(false);

        JPanel searchWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        searchWrap.setOpaque(false);
        JLabel searchLbl = new JLabel("Search Suppliers:");
        searchLbl.setFont(Theme.FONT_BODY_BOLD);
        searchLbl.setForeground(Theme.TEXT_PRIMARY);
        searchWrap.add(searchLbl);

        searchField = Theme.createTextField(18);
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { performSearch(); }
            @Override
            public void removeUpdate(DocumentEvent e) { performSearch(); }
            @Override
            public void changedUpdate(DocumentEvent e) { performSearch(); }
        });
        searchWrap.add(searchField);
        topBar.add(searchWrap, BorderLayout.WEST);

        Theme.AnimatedButton refreshBtn = Theme.AnimatedButton.subtle("Refresh");
        refreshBtn.addActionListener(e -> {
            refreshData();
            Theme.showToast(this, "Suppliers list refreshed.", Theme.PRIMARY_TEAL);
        });
        topBar.add(refreshBtn, BorderLayout.EAST);
        listCard.add(topBar, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(
                new String[]{"ID", "Supplier Name", "Contact Number", "Email", "Address"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        supplierTable = new JTable(tableModel);
        supplierTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(supplierTable);
        Theme.styleTable(supplierTable, scroll);
        supplierTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        supplierTable.getColumnModel().getColumn(1).setPreferredWidth(185);
        supplierTable.getColumnModel().getColumn(2).setPreferredWidth(130);
        supplierTable.getColumnModel().getColumn(3).setPreferredWidth(180);
        supplierTable.getColumnModel().getColumn(4).setPreferredWidth(230);

        supplierTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedRowIntoForm();
            }
        });
        listCard.add(scroll, BorderLayout.CENTER);

        // Right: Supplier Editor Card
        Theme.RoundedPanel formCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        formCard.setLayout(new BorderLayout(0, 14));
        formCard.setBorder(new EmptyBorder(20, 22, 20, 22));

        JPanel formHeader = new JPanel();
        formHeader.setLayout(new BoxLayout(formHeader, BoxLayout.Y_AXIS));
        formHeader.setOpaque(false);
        formModeLabel = new JLabel("Add New Supplier");
        formModeLabel.setFont(Theme.FONT_SECTION);
        formModeLabel.setForeground(Theme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Select a row to edit or delete. Referenced suppliers cannot be deleted.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_SECONDARY);
        formHeader.add(formModeLabel);
        formHeader.add(Box.createVerticalStrut(4));
        formHeader.add(sub);
        formCard.add(formHeader, BorderLayout.NORTH);

        JPanel fields = new JPanel();
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        fields.setOpaque(false);

        nameField = Theme.createTextField(20);
        phoneField = Theme.createTextField(20);
        emailField = Theme.createTextField(20);
        addressField = Theme.createTextField(20);

        addFormField(fields, "Supplier Name *", nameField);
        addFormField(fields, "Contact Number *", phoneField);
        addFormField(fields, "Email Address *", emailField);
        addFormField(fields, "Street Address *", addressField);
        fields.add(Box.createVerticalGlue());

        formCard.add(fields, BorderLayout.CENTER);

        JPanel btnGrid = new JPanel(new GridLayout(2, 2, 10, 10));
        btnGrid.setOpaque(false);

        Theme.AnimatedButton addBtn = Theme.AnimatedButton.primary("Add Supplier");
        addBtn.addActionListener(e -> addSupplier());

        Theme.AnimatedButton updateBtn = Theme.AnimatedButton.secondary("Update Selected");
        updateBtn.addActionListener(e -> updateSupplier());

        Theme.AnimatedButton deleteBtn = Theme.AnimatedButton.danger("Delete Selected");
        deleteBtn.addActionListener(e -> deleteSupplier());

        Theme.AnimatedButton clearBtn = Theme.AnimatedButton.subtle("Clear Form");
        clearBtn.addActionListener(e -> clearForm());

        btnGrid.add(addBtn);
        btnGrid.add(updateBtn);
        btnGrid.add(deleteBtn);
        btnGrid.add(clearBtn);
        formCard.add(btnGrid, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listCard, formCard);
        split.setResizeWeight(0.64);
        split.setDividerSize(10);
        split.setBorder(null);
        split.setOpaque(false);
        split.setBackground(Theme.BG_APP);
        add(split, BorderLayout.CENTER);
    }

    private void addFormField(JPanel parent, String label, JTextField field) {
        JLabel lbl = Theme.createFieldLabel(label);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 40));
        parent.add(lbl);
        parent.add(Box.createVerticalStrut(5));
        parent.add(field);
        parent.add(Box.createVerticalStrut(12));
    }

    public void refreshData() {
        performSearch();
    }

    private void performSearch() {
        String keyword = searchField != null ? searchField.getText() : "";
        try {
            currentSuppliers = inventoryManager.searchSuppliers(keyword);
            tableModel.setRowCount(0);
            for (Supplier s : currentSuppliers) {
                tableModel.addRow(new Object[]{
                        s.getSupplierId(),
                        s.getSupplierName(),
                        s.getContactNumber(),
                        s.getEmail(),
                        s.getAddress()
                });
            }
        } catch (MediStockException ex) {
            // Avoid interrupting user typing if DB is offline
        }
    }

    private void loadSelectedRowIntoForm() {
        int viewRow = supplierTable.getSelectedRow();
        if (viewRow < 0) return;
        int modelRow = supplierTable.convertRowIndexToModel(viewRow);
        int id = Integer.parseInt(tableModel.getValueAt(modelRow, 0).toString());
        for (Supplier s : currentSuppliers) {
            if (s.getSupplierId() == id) {
                selectedSupplierId = s.getSupplierId();
                formModeLabel.setText("Editing Supplier #" + selectedSupplierId);
                nameField.setText(s.getSupplierName());
                phoneField.setText(s.getContactNumber());
                emailField.setText(s.getEmail());
                addressField.setText(s.getAddress());
                break;
            }
        }
    }

    private void addSupplier() {
        try {
            Supplier s = new Supplier(
                    0,
                    nameField.getText(),
                    phoneField.getText(),
                    emailField.getText(),
                    addressField.getText()
            );
            Supplier saved = inventoryManager.addSupplier(s);
            clearForm();
            Theme.showToast(this, "Supplier '" + saved.getSupplierName() + "' added.", Theme.PRIMARY_TEAL);
            notifyChanged();
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Add Supplier Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateSupplier() {
        if (selectedSupplierId <= 0) {
            JOptionPane.showMessageDialog(this,
                    "Please select a supplier row from the table to update.",
                    "No Supplier Selected",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            Supplier s = new Supplier(
                    selectedSupplierId,
                    nameField.getText(),
                    phoneField.getText(),
                    emailField.getText(),
                    addressField.getText()
            );
            inventoryManager.updateSupplier(s);
            Theme.showToast(this, "Supplier #" + selectedSupplierId + " updated.", Theme.ACCENT_BLUE);
            clearForm();
            notifyChanged();
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Update Supplier Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSupplier() {
        if (selectedSupplierId <= 0) {
            JOptionPane.showMessageDialog(this,
                    "Please select a supplier row from the table to delete.",
                    "No Supplier Selected",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete supplier #" + selectedSupplierId + " (" + nameField.getText().trim() + ")?",
                "Confirm Delete Supplier",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            inventoryManager.deleteSupplier(selectedSupplierId);
            Theme.showToast(this, "Supplier deleted.", Theme.WARNING_ORANGE);
            clearForm();
            notifyChanged();
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Delete Supplier", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearForm() {
        selectedSupplierId = -1;
        formModeLabel.setText("Add New Supplier");
        nameField.setText("");
        phoneField.setText("");
        emailField.setText("");
        addressField.setText("");
        supplierTable.clearSelection();
    }

    private void notifyChanged() {
        if (onDataChanged != null) {
            onDataChanged.run();
        } else {
            refreshData();
        }
    }
}
