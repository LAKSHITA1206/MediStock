package gui;

import manager.InventoryManager;
import model.Medicine;
import model.StockTransaction;
import utils.MediStockException;
import utils.ValidationUtils;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Handles stock purchases, sales/reductions, and audit adjustments while enforcing
 * non-negative stock rules and displaying complete transaction history.
 */
public class TransactionPanel extends JPanel {
    private static final DateTimeFormatter TXN_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String OP_PURCHASE = "Purchase / Add Stock (+)";
    private static final String OP_SALE = "Sale / Reduce Stock (-)";
    private static final String OP_ADJUST_ADD = "Adjustment Increase (+)";
    private static final String OP_ADJUST_SUB = "Adjustment Reduction (-)";
    private static final String OP_ADJUST_SET = "Audit Set Exact Stock (=)";

    private final InventoryManager inventoryManager;
    private final Runnable onDataChanged;

    private JComboBox<Medicine> medicineCombo;
    private JComboBox<String> operationCombo;
    private JTextField qtyField;
    private JTextField notesField;
    private JLabel stockPreviewLabel;

    private JComboBox<String> historyTypeFilter;
    private JTextField historySearchField;
    private DefaultTableModel historyModel;
    private JTable historyTable;

    public TransactionPanel(InventoryManager inventoryManager, Runnable onDataChanged) {
        this.inventoryManager = inventoryManager;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        // Top Card: Record Stock Operation
        Theme.RoundedPanel actionCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        actionCard.setLayout(new BorderLayout(0, 12));
        actionCard.setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel headRow = new JPanel(new BorderLayout());
        headRow.setOpaque(false);
        JLabel title = new JLabel("Stock Management & Movement");
        title.setFont(Theme.FONT_SECTION);
        title.setForeground(Theme.TEXT_PRIMARY);
        stockPreviewLabel = new JLabel("Select a medicine to preview stock impact");
        stockPreviewLabel.setFont(Theme.FONT_BODY_BOLD);
        stockPreviewLabel.setForeground(Theme.PRIMARY_TEAL_DARK);
        headRow.add(title, BorderLayout.WEST);
        headRow.add(stockPreviewLabel, BorderLayout.EAST);
        actionCard.add(headRow, BorderLayout.NORTH);

        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        medicineCombo = Theme.createComboBox(new JComboBox<>());
        medicineCombo.setPreferredSize(new Dimension(280, 38));
        medicineCombo.addActionListener(e -> updateStockPreview());

        operationCombo = Theme.createComboBox(new JComboBox<>(new String[]{
                OP_PURCHASE, OP_SALE, OP_ADJUST_ADD, OP_ADJUST_SUB, OP_ADJUST_SET
        }));
        operationCombo.setPreferredSize(new Dimension(230, 38));
        operationCombo.addActionListener(e -> updateStockPreview());

        qtyField = Theme.createTextField(10);
        qtyField.setPreferredSize(new Dimension(110, 38));
        qtyField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { updateStockPreview(); }
            @Override
            public void removeUpdate(DocumentEvent e) { updateStockPreview(); }
            @Override
            public void changedUpdate(DocumentEvent e) { updateStockPreview(); }
        });

        notesField = Theme.createTextField(20);
        notesField.setPreferredSize(new Dimension(240, 38));

        gbc.gridy = 0;
        gbc.gridx = 0; gbc.weightx = 0.30;
        formGrid.add(wrapField("Medicine *", medicineCombo), gbc);

        gbc.gridx = 1; gbc.weightx = 0.25;
        formGrid.add(wrapField("Transaction Operation *", operationCombo), gbc);

        gbc.gridx = 2; gbc.weightx = 0.13;
        formGrid.add(wrapField("Quantity *", qtyField), gbc);

        gbc.gridx = 3; gbc.weightx = 0.32;
        formGrid.add(wrapField("Remarks / Notes", notesField), gbc);

        actionCard.add(formGrid, BorderLayout.CENTER);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnRow.setOpaque(false);
        Theme.AnimatedButton applyBtn = Theme.AnimatedButton.primary("Execute Stock Update");
        applyBtn.addActionListener(e -> executeTransaction());
        btnRow.add(applyBtn);
        actionCard.add(btnRow, BorderLayout.SOUTH);

        add(actionCard, BorderLayout.NORTH);

        // Lower Card: Transaction History Table
        Theme.RoundedPanel historyCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        historyCard.setLayout(new BorderLayout(0, 12));
        historyCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);

        JLabel histTitle = new JLabel("Stock Transaction Ledger");
        histTitle.setFont(Theme.FONT_SECTION);
        histTitle.setForeground(Theme.TEXT_PRIMARY);
        filterBar.add(histTitle, BorderLayout.WEST);

        JPanel rightFilters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightFilters.setOpaque(false);

        historySearchField = Theme.createTextField(16);
        historySearchField.setToolTipText("Filter by medicine name, ID, or notes");
        historySearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { loadTransactionHistory(); }
            @Override
            public void removeUpdate(DocumentEvent e) { loadTransactionHistory(); }
            @Override
            public void changedUpdate(DocumentEvent e) { loadTransactionHistory(); }
        });
        rightFilters.add(new JLabel("Search:"));
        rightFilters.add(historySearchField);

        historyTypeFilter = Theme.createComboBox(new JComboBox<>(new String[]{
                "ALL", StockTransaction.TYPE_PURCHASE, StockTransaction.TYPE_SALE, StockTransaction.TYPE_ADJUSTMENT
        }));
        historyTypeFilter.setPreferredSize(new Dimension(145, 38));
        historyTypeFilter.addActionListener(e -> loadTransactionHistory());
        rightFilters.add(new JLabel("Type:"));
        rightFilters.add(historyTypeFilter);

        Theme.AnimatedButton refreshBtn = Theme.AnimatedButton.subtle("Refresh");
        refreshBtn.addActionListener(e -> refreshData());
        rightFilters.add(refreshBtn);

        filterBar.add(rightFilters, BorderLayout.EAST);
        historyCard.add(filterBar, BorderLayout.NORTH);

        historyModel = new DefaultTableModel(
                new String[]{"Txn ID", "Med ID", "Medicine Name", "Type", "Quantity", "Timestamp", "Notes"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        historyTable = new JTable(historyModel);
        JScrollPane scroll = new JScrollPane(historyTable);
        Theme.styleTable(historyTable, scroll);
        historyTable.setDefaultRenderer(Object.class, new LedgerRenderer());

        historyTable.getColumnModel().getColumn(0).setPreferredWidth(60);
        historyTable.getColumnModel().getColumn(1).setPreferredWidth(60);
        historyTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        historyTable.getColumnModel().getColumn(3).setPreferredWidth(105);
        historyTable.getColumnModel().getColumn(4).setPreferredWidth(75);
        historyTable.getColumnModel().getColumn(5).setPreferredWidth(155);
        historyTable.getColumnModel().getColumn(6).setPreferredWidth(280);

        historyCard.add(scroll, BorderLayout.CENTER);
        add(historyCard, BorderLayout.CENTER);
    }

    private JPanel wrapField(String label, Component comp) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        JLabel lbl = Theme.createFieldLabel(label);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (comp instanceof javax.swing.JComponent) {
            ((javax.swing.JComponent) comp).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        p.add(lbl);
        p.add(Box.createVerticalStrut(5));
        p.add(comp);
        return p;
    }

    public void refreshData() {
        try {
            Medicine prev = (Medicine) medicineCombo.getSelectedItem();
            int prevId = prev != null ? prev.getProductId() : -1;

            List<Medicine> meds = inventoryManager.getAllMedicines();
            medicineCombo.removeAllItems();
            for (Medicine m : meds) {
                medicineCombo.addItem(m);
                if (m.getProductId() == prevId) {
                    medicineCombo.setSelectedItem(m);
                }
            }
            updateStockPreview();
            loadTransactionHistory();
        } catch (MediStockException ex) {
            // Handled cleanly if DB not yet connected
        }
    }

    private void loadTransactionHistory() {
        try {
            String type = historyTypeFilter.getSelectedItem() != null
                    ? historyTypeFilter.getSelectedItem().toString() : "ALL";
            String kw = historySearchField != null ? historySearchField.getText() : "";
            List<StockTransaction> txns = inventoryManager.getTransactions(type, kw);
            historyModel.setRowCount(0);
            for (StockTransaction t : txns) {
                historyModel.addRow(new Object[]{
                        t.getTransactionId(),
                        t.getMedicineId(),
                        t.getMedicineName(),
                        t.getTransactionType(),
                        t.getQuantity(),
                        t.getTransactionDate() != null ? t.getTransactionDate().format(TXN_FMT) : "",
                        t.getNotes()
                });
            }
        } catch (MediStockException ex) {
            // Ignore live-typing refresh error
        }
    }

    private void updateStockPreview() {
        Medicine med = (Medicine) medicineCombo.getSelectedItem();
        if (med == null) {
            stockPreviewLabel.setText("No medicines available");
            stockPreviewLabel.setForeground(Theme.TEXT_SECONDARY);
            return;
        }
        int cur = med.getQuantity();
        String op = operationCombo.getSelectedItem() != null ? operationCombo.getSelectedItem().toString() : OP_PURCHASE;
        String rawQty = qtyField.getText().trim();
        if (rawQty.isEmpty()) {
            stockPreviewLabel.setText("Current Stock: " + cur + " units");
            stockPreviewLabel.setForeground(Theme.PRIMARY_TEAL_DARK);
            return;
        }
        try {
            int qty = Integer.parseInt(rawQty);
            int next;
            if (OP_PURCHASE.equals(op) || OP_ADJUST_ADD.equals(op)) {
                next = cur + qty;
            } else if (OP_SALE.equals(op) || OP_ADJUST_SUB.equals(op)) {
                next = cur - qty;
            } else {
                next = qty;
            }

            if (qty < 0 || next < 0) {
                stockPreviewLabel.setText("Invalid: Stock cannot become negative (" + next + ")");
                stockPreviewLabel.setForeground(Theme.DANGER_RED);
            } else {
                stockPreviewLabel.setText(String.format("Stock Preview: %d -> %d units", cur, next));
                stockPreviewLabel.setForeground(Theme.PRIMARY_TEAL_DARK);
            }
        } catch (NumberFormatException ex) {
            stockPreviewLabel.setText("Enter a valid whole number for quantity");
            stockPreviewLabel.setForeground(Theme.WARNING_ORANGE);
        }
    }

    private void executeTransaction() {
        Medicine med = (Medicine) medicineCombo.getSelectedItem();
        if (med == null) {
            JOptionPane.showMessageDialog(this, "Please select a medicine first.", "No Medicine", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String op = operationCombo.getSelectedItem() != null ? operationCombo.getSelectedItem().toString() : OP_PURCHASE;
        String notes = notesField.getText().trim();

        try {
            if (OP_ADJUST_SET.equals(op)) {
                int targetQty = ValidationUtils.parseValidQuantity(qtyField.getText(), "Target Stock Quantity", 0);
                inventoryManager.adjustStockTo(med.getProductId(), targetQty, notes);
            } else {
                int qty = ValidationUtils.parseValidQuantity(qtyField.getText(), "Quantity", 1);
                if (OP_PURCHASE.equals(op)) {
                    inventoryManager.increaseStock(med.getProductId(), qty, StockTransaction.TYPE_PURCHASE, notes);
                } else if (OP_ADJUST_ADD.equals(op)) {
                    inventoryManager.increaseStock(med.getProductId(), qty, StockTransaction.TYPE_ADJUSTMENT, notes);
                } else if (OP_SALE.equals(op)) {
                    inventoryManager.decreaseStock(med.getProductId(), qty, StockTransaction.TYPE_SALE, notes);
                } else if (OP_ADJUST_SUB.equals(op)) {
                    inventoryManager.decreaseStock(med.getProductId(), qty, StockTransaction.TYPE_ADJUSTMENT, notes);
                }
            }

            qtyField.setText("");
            notesField.setText("");
            Theme.showToast(this, "Stock updated and transaction logged for " + med.getName(), Theme.PRIMARY_TEAL);
            if (onDataChanged != null) {
                onDataChanged.run();
            } else {
                refreshData();
            }
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Stock Transaction Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class LedgerRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
            if (!isSelected) {
                lbl.setBackground(row % 2 == 0 ? Color.WHITE : Theme.TABLE_STRIPE);
                lbl.setForeground(Theme.TEXT_PRIMARY);
            }
            if (column == 3 && value != null) {
                String t = value.toString();
                lbl.setFont(Theme.FONT_BODY_BOLD);
                if (StockTransaction.TYPE_PURCHASE.equals(t)) {
                    lbl.setForeground(Theme.SUCCESS_GREEN);
                } else if (StockTransaction.TYPE_SALE.equals(t)) {
                    lbl.setForeground(Theme.DANGER_RED);
                } else {
                    lbl.setForeground(Theme.ACCENT_BLUE);
                }
            } else {
                lbl.setFont(Theme.FONT_BODY);
            }
            return lbl;
        }
    }
}
