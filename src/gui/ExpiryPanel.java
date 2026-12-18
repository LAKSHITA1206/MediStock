package gui;

import manager.AlertManager;
import manager.InventoryManager;
import model.Medicine;
import utils.MediStockException;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.List;

/**
 * Monitors expired medicines and medicines expiring within 30, 60, and 90 days.
 * Highlights expired items in red and low-stock items in orange.
 */
public class ExpiryPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "Medicine Name", "Batch #", "Category", "Qty", "Expiry Date", "Days Left", "Supplier", "Risk Status"
    };

    private final InventoryManager inventoryManager;
    private final AlertManager alertManager;

    private JTabbedPane tabbedPane;
    private DefaultTableModel expiredModel;
    private DefaultTableModel exp30Model;
    private DefaultTableModel exp60Model;
    private DefaultTableModel exp90Model;
    private JLabel summaryLabel;

    public ExpiryPanel(InventoryManager inventoryManager, AlertManager alertManager) {
        this.inventoryManager = inventoryManager;
        this.alertManager = alertManager;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        Theme.RoundedPanel topBar = new Theme.RoundedPanel(14, Color.WHITE, Theme.BORDER_SUBTLE, true);
        topBar.setLayout(new BorderLayout(12, 0));
        topBar.setBorder(new EmptyBorder(14, 18, 14, 18));

        summaryLabel = new JLabel("Expiry Surveillance — Live Database Scan");
        summaryLabel.setFont(Theme.FONT_SECTION);
        summaryLabel.setForeground(Theme.TEXT_PRIMARY);
        topBar.add(summaryLabel, BorderLayout.WEST);

        JPanel rightInfo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        rightInfo.setOpaque(false);
        JLabel legend = new JLabel("Red Highlight = Expired   |   Orange Highlight = Low Stock");
        legend.setFont(Theme.FONT_SMALL);
        legend.setForeground(Theme.TEXT_SECONDARY);
        rightInfo.add(legend);

        Theme.AnimatedButton refreshBtn = Theme.AnimatedButton.primary("Scan Expiry Now");
        refreshBtn.addActionListener(e -> {
            refreshData();
            Theme.showToast(this, "Expiry scan complete.", Theme.PRIMARY_TEAL);
        });
        rightInfo.add(refreshBtn);
        topBar.add(rightInfo, BorderLayout.EAST);

        add(topBar, BorderLayout.NORTH);

        Theme.RoundedPanel tabsCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        tabsCard.setLayout(new BorderLayout());
        tabsCard.setBorder(new EmptyBorder(12, 14, 14, 14));

        tabbedPane = new JTabbedPane();
        tabbedPane.setFont(Theme.FONT_BODY_BOLD);
        tabbedPane.setBackground(Color.WHITE);

        expiredModel = createReadOnlyModel();
        exp30Model = createReadOnlyModel();
        exp60Model = createReadOnlyModel();
        exp90Model = createReadOnlyModel();

        tabbedPane.addTab("Expired Medicines (0)", buildTableTab(expiredModel));
        tabbedPane.addTab("Within 30 Days (0)", buildTableTab(exp30Model));
        tabbedPane.addTab("Within 60 Days (0)", buildTableTab(exp60Model));
        tabbedPane.addTab("Within 90 Days (0)", buildTableTab(exp90Model));

        tabsCard.add(tabbedPane, BorderLayout.CENTER);
        add(tabsCard, BorderLayout.CENTER);
    }

    private DefaultTableModel createReadOnlyModel() {
        return new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JScrollPane buildTableTab(DefaultTableModel model) {
        JTable table = new JTable(model);
        JScrollPane scroll = new JScrollPane(table);
        Theme.styleTable(table, scroll);
        table.setDefaultRenderer(Object.class, new ExpiryHighlightRenderer(model));

        int[] widths = {45, 185, 105, 115, 55, 105, 95, 165, 145};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        return scroll;
    }

    public void refreshData() {
        try {
            List<Medicine> all = inventoryManager.getAllMedicines();
            List<Medicine> expired = alertManager.getExpiredMedicines(all);
            List<Medicine> in30 = alertManager.getMedicinesExpiringWithin(all, 30);
            List<Medicine> in60 = alertManager.getMedicinesExpiringWithin(all, 60);
            List<Medicine> in90 = alertManager.getMedicinesExpiringWithin(all, 90);

            populateModel(expiredModel, expired);
            populateModel(exp30Model, in30);
            populateModel(exp60Model, in60);
            populateModel(exp90Model, in90);

            tabbedPane.setTitleAt(0, "Expired Medicines (" + expired.size() + ")");
            tabbedPane.setTitleAt(1, "Within 30 Days (" + in30.size() + ")");
            tabbedPane.setTitleAt(2, "Within 60 Days (" + in60.size() + ")");
            tabbedPane.setTitleAt(3, "Within 90 Days (" + in90.size() + ")");

            summaryLabel.setText(String.format(
                    "Expiry Surveillance: %d Expired  |  %d in 30d  |  %d in 60d  |  %d in 90d",
                    expired.size(), in30.size(), in60.size(), in90.size()
            ));
        } catch (MediStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Expiry Check Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void populateModel(DefaultTableModel model, List<Medicine> list) {
        model.setRowCount(0);
        int threshold = alertManager.getLowStockThreshold();
        for (Medicine m : list) {
            long days = m.daysUntilExpiry();
            String daysText = days < 0 ? (Math.abs(days) + "d overdue") : (days + " day(s)");
            String risk;
            if (m.isExpired()) {
                risk = m.isLowStock(threshold) ? "EXPIRED + LOW STOCK" : "EXPIRED";
            } else if (m.isLowStock(threshold)) {
                risk = "LOW STOCK + EXPIRING";
            } else if (days <= 30) {
                risk = "URGENT (<30D)";
            } else {
                risk = "MONITOR";
            }

            model.addRow(new Object[]{
                    m.getProductId(),
                    m.getName(),
                    m.getBatchNumber(),
                    m.getCategory(),
                    m.getQuantity(),
                    m.getExpiryDate() != null ? m.getExpiryDate().toString() : "",
                    daysText,
                    m.getSupplierName() != null ? m.getSupplierName() : ("Supplier #" + m.getSupplierId()),
                    risk
            });
        }
    }

    private class ExpiryHighlightRenderer extends DefaultTableCellRenderer {
        private final DefaultTableModel model;

        ExpiryHighlightRenderer(DefaultTableModel model) {
            this.model = model;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setBorder(new EmptyBorder(0, 10, 0, 10));

            int modelRow = table.convertRowIndexToModel(row);
            String risk = String.valueOf(model.getValueAt(modelRow, 8));
            int qty = Integer.parseInt(model.getValueAt(modelRow, 4).toString());
            boolean isExpired = risk.contains("EXPIRED");
            boolean isLow = qty <= alertManager.getLowStockThreshold();

            lbl.setFont((column == 8 || column == 1) ? Theme.FONT_BODY_BOLD : Theme.FONT_BODY);

            if (isSelected) {
                lbl.setBackground(Theme.TABLE_SELECTION);
                lbl.setForeground(Theme.TEXT_PRIMARY);
            } else if (isExpired) {
                lbl.setBackground(Theme.DANGER_RED_SOFT);
                lbl.setForeground(column == 8 || column == 6 ? Theme.DANGER_RED : Theme.TEXT_PRIMARY);
            } else if (isLow) {
                lbl.setBackground(Theme.WARNING_ORANGE_SOFT);
                lbl.setForeground(column == 8 || column == 4 ? Theme.WARNING_ORANGE : Theme.TEXT_PRIMARY);
            } else {
                lbl.setBackground(row % 2 == 0 ? Color.WHITE : Theme.TABLE_STRIPE);
                lbl.setForeground(column == 8 ? new Color(180, 83, 9) : Theme.TEXT_PRIMARY);
            }
            return lbl;
        }
    }
}
