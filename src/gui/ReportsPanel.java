package gui;

import manager.AlertManager;
import manager.InventoryManager;
import model.Medicine;
import model.StockTransaction;
import utils.CSVExporter;
import utils.MediStockException;

import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates live Inventory, Low-Stock, Expiry, and Stock Transaction reports
 * with one-click CSV export.
 */
public class ReportsPanel extends JPanel {
    private static final String REPORT_INVENTORY = "Complete Inventory Report";
    private static final String REPORT_LOW_STOCK = "Low-Stock Report";
    private static final String REPORT_EXPIRY = "Expiry Monitoring Report";
    private static final String REPORT_TRANSACTIONS = "Stock Transaction Report";

    private static final DateTimeFormatter TXN_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final InventoryManager inventoryManager;
    private final AlertManager alertManager;

    private String activeReport = REPORT_INVENTORY;
    private Theme.AnimatedButton invBtn;
    private Theme.AnimatedButton lowBtn;
    private Theme.AnimatedButton expBtn;
    private Theme.AnimatedButton txnBtn;

    private JLabel reportSummaryLabel;
    private DefaultTableModel reportModel;
    private JTable reportTable;

    public ReportsPanel(InventoryManager inventoryManager, AlertManager alertManager) {
        this.inventoryManager = inventoryManager;
        this.alertManager = alertManager;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        Theme.RoundedPanel toolbar = new Theme.RoundedPanel(14, Color.WHITE, Theme.BORDER_SUBTLE, true);
        toolbar.setLayout(new BorderLayout(12, 8));
        toolbar.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel tabsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tabsRow.setOpaque(false);

        invBtn = createReportTabButton(REPORT_INVENTORY);
        lowBtn = createReportTabButton(REPORT_LOW_STOCK);
        expBtn = createReportTabButton(REPORT_EXPIRY);
        txnBtn = createReportTabButton(REPORT_TRANSACTIONS);

        tabsRow.add(invBtn);
        tabsRow.add(lowBtn);
        tabsRow.add(expBtn);
        tabsRow.add(txnBtn);
        toolbar.add(tabsRow, BorderLayout.WEST);

        JPanel exportRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        exportRow.setOpaque(false);

        Theme.AnimatedButton refreshBtn = Theme.AnimatedButton.subtle("Regenerate");
        refreshBtn.addActionListener(e -> generateActiveReport());
        exportRow.add(refreshBtn);

        Theme.AnimatedButton exportBtn = Theme.AnimatedButton.primary("Export CSV");
        exportBtn.addActionListener(e -> exportCsv());
        exportRow.add(exportBtn);
        toolbar.add(exportRow, BorderLayout.EAST);

        add(toolbar, BorderLayout.NORTH);

        Theme.RoundedPanel previewCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        previewCard.setLayout(new BorderLayout(0, 12));
        previewCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        reportSummaryLabel = new JLabel("Select a report type above");
        reportSummaryLabel.setFont(Theme.FONT_BODY_BOLD);
        reportSummaryLabel.setForeground(Theme.TEXT_SECONDARY);
        previewCard.add(reportSummaryLabel, BorderLayout.NORTH);

        reportModel = new DefaultTableModel();
        reportTable = new JTable(reportModel);
        JScrollPane scroll = new JScrollPane(reportTable);
        Theme.styleTable(reportTable, scroll);
        previewCard.add(scroll, BorderLayout.CENTER);

        add(previewCard, BorderLayout.CENTER);
        updateButtonHighlights();
    }

    private Theme.AnimatedButton createReportTabButton(String reportName) {
        Theme.AnimatedButton btn = Theme.AnimatedButton.subtle(reportName);
        btn.addActionListener(e -> {
            activeReport = reportName;
            updateButtonHighlights();
            generateActiveReport();
        });
        return btn;
    }

    private void updateButtonHighlights() {
        applyActiveStyle(invBtn, REPORT_INVENTORY.equals(activeReport));
        applyActiveStyle(lowBtn, REPORT_LOW_STOCK.equals(activeReport));
        applyActiveStyle(expBtn, REPORT_EXPIRY.equals(activeReport));
        applyActiveStyle(txnBtn, REPORT_TRANSACTIONS.equals(activeReport));
    }

    private void applyActiveStyle(Theme.AnimatedButton btn, boolean active) {
        if (active) {
            btn.setColors(Theme.ACCENT_BLUE, Theme.ACCENT_BLUE_DARK, Color.WHITE);
        } else {
            btn.setColors(new Color(235, 242, 249), new Color(219, 231, 243), Theme.TEXT_PRIMARY);
        }
    }

    public void refreshData() {
        generateActiveReport();
    }

    private void generateActiveReport() {
        try {
            if (REPORT_INVENTORY.equals(activeReport)) {
                buildInventoryReport();
            } else if (REPORT_LOW_STOCK.equals(activeReport)) {
                buildLowStockReport();
            } else if (REPORT_EXPIRY.equals(activeReport)) {
                buildExpiryReport();
            } else {
                buildTransactionReport();
            }
        } catch (MediStockException ex) {
            reportSummaryLabel.setText("Error generating report: " + ex.getMessage());
        }
    }

    private void buildInventoryReport() throws MediStockException {
        List<Medicine> meds = inventoryManager.getAllMedicines();
        String[] cols = {
                "ID", "Medicine Name", "Type", "Category", "Manufacturer",
                "Batch #", "Price ($)", "Qty", "Total Value ($)", "Expiry Date", "Supplier"
        };
        DefaultTableModel model = readOnlyModel(cols);
        double grandTotal = 0;
        int totalUnits = 0;
        for (Medicine m : meds) {
            double val = m.calculateTotalValue();
            grandTotal += val;
            totalUnits += m.getQuantity();
            model.addRow(new Object[]{
                    m.getProductId(), m.getName(), m.getMedicineType(), m.getCategory(),
                    m.getManufacturer(), m.getBatchNumber(),
                    String.format("%.2f", m.getPrice()), m.getQuantity(),
                    String.format("%.2f", val),
                    m.getExpiryDate() != null ? m.getExpiryDate().toString() : "",
                    m.getSupplierName()
            });
        }
        applyModel(model);
        reportSummaryLabel.setText(String.format(
                "Complete Inventory Report (%s) — %d Medicines | %d Total Units | Total Value: $%,.2f",
                LocalDate.now(), meds.size(), totalUnits, grandTotal));
    }

    private void buildLowStockReport() throws MediStockException {
        List<Medicine> meds = alertManager.getLowStockMedicines(inventoryManager.getAllMedicines());
        String[] cols = {
                "ID", "Medicine Name", "Batch #", "Category", "Current Qty",
                "Threshold", "Shortfall", "Unit Price ($)", "Supplier"
        };
        DefaultTableModel model = readOnlyModel(cols);
        int threshold = alertManager.getLowStockThreshold();
        for (Medicine m : meds) {
            int shortfall = Math.max(0, threshold - m.getQuantity());
            model.addRow(new Object[]{
                    m.getProductId(), m.getName(), m.getBatchNumber(), m.getCategory(),
                    m.getQuantity(), threshold, shortfall,
                    String.format("%.2f", m.getPrice()), m.getSupplierName()
            });
        }
        applyModel(model);
        reportSummaryLabel.setText(String.format(
                "Low-Stock Report (Threshold <= %d units) — %d item(s) need replenishment",
                threshold, meds.size()));
    }

    private void buildExpiryReport() throws MediStockException {
        List<Medicine> all = inventoryManager.getAllMedicines();
        List<Medicine> expired = alertManager.getExpiredMedicines(all);
        List<Medicine> near90 = alertManager.getMedicinesExpiringWithin(all, 90);

        String[] cols = {
                "ID", "Medicine Name", "Batch #", "Category", "Qty", "Expiry Date",
                "Days Remaining", "Status", "Stock Value at Risk ($)"
        };
        DefaultTableModel model = readOnlyModel(cols);
        double riskValue = 0;

        for (Medicine m : expired) {
            double val = m.calculateTotalValue();
            riskValue += val;
            model.addRow(new Object[]{
                    m.getProductId(), m.getName(), m.getBatchNumber(), m.getCategory(),
                    m.getQuantity(), m.getExpiryDate(),
                    m.daysUntilExpiry() + " days", "EXPIRED", String.format("%.2f", val)
            });
        }
        for (Medicine m : near90) {
            double val = m.calculateTotalValue();
            riskValue += val;
            long days = m.daysUntilExpiry();
            String status = days <= 30 ? "EXPIRING <= 30D" : (days <= 60 ? "EXPIRING <= 60D" : "EXPIRING <= 90D");
            model.addRow(new Object[]{
                    m.getProductId(), m.getName(), m.getBatchNumber(), m.getCategory(),
                    m.getQuantity(), m.getExpiryDate(),
                    days + " days", status, String.format("%.2f", val)
            });
        }
        applyModel(model);
        reportSummaryLabel.setText(String.format(
                "Expiry Report — %d Expired + %d Expiring Within 90 Days | Value at Risk: $%,.2f",
                expired.size(), near90.size(), riskValue));
    }

    private void buildTransactionReport() throws MediStockException {
        List<StockTransaction> txns = inventoryManager.getAllTransactions();
        String[] cols = {
                "Txn ID", "Medicine ID", "Medicine Name", "Transaction Type", "Quantity", "Date & Time", "Notes"
        };
        DefaultTableModel model = readOnlyModel(cols);
        for (StockTransaction t : txns) {
            model.addRow(new Object[]{
                    t.getTransactionId(), t.getMedicineId(), t.getMedicineName(),
                    t.getTransactionType(), t.getQuantity(),
                    t.getTransactionDate() != null ? t.getTransactionDate().format(TXN_FMT) : "",
                    t.getNotes()
            });
        }
        applyModel(model);
        reportSummaryLabel.setText(String.format(
                "Stock Transaction Report — %d recorded stock movements", txns.size()));
    }

    private DefaultTableModel readOnlyModel(String[] cols) {
        return new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void applyModel(DefaultTableModel model) {
        this.reportModel = model;
        this.reportTable.setModel(model);
    }

    private void exportCsv() {
        if (reportModel.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this,
                    "There are no rows in the current report to export.",
                    "Nothing to Export",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export " + activeReport + " to CSV");
        String defaultName = activeReport.toLowerCase().replace(" ", "_") + "_" + LocalDate.now() + ".csv";
        chooser.setSelectedFile(new File(defaultName));
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));

        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".csv")) {
                file = new File(file.getParentFile(), file.getName() + ".csv");
            }
            try {
                CSVExporter.exportTableModel(reportModel, file);
                Theme.showToast(this, "Exported CSV: " + file.getName(), Theme.SUCCESS_GREEN);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Failed to export CSV file: " + ex.getMessage(),
                        "Export Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
