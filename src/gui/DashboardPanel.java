package gui;

import manager.AlertManager;
import manager.InventoryManager;
import model.Medicine;
import model.StockTransaction;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/**
 * Main overview dashboard displaying animated KPI counters, an animated stock health bar,
 * recent stock transactions, and real-time expiry/low-stock alerts.
 */
public class DashboardPanel extends JPanel {
    private static final DateTimeFormatter TXN_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final InventoryManager inventoryManager;
    private final AlertManager alertManager;
    private final Consumer<String> navigator;
    private final Runnable onThresholdChanged;

    private Theme.AnimatedStatCard totalMedicinesCard;
    private Theme.AnimatedStatCard totalUnitsCard;
    private Theme.AnimatedStatCard lowStockCard;
    private Theme.AnimatedStatCard expiredCard;
    private Theme.AnimatedStatCard nearExpiryCard;

    private HealthBarPanel healthBarPanel;
    private JLabel thresholdBadgeLabel;

    private DefaultTableModel recentTxnModel;
    private JTable recentTxnTable;
    private DefaultListModel<AlertManager.AlertItem> alertsModel;

    public DashboardPanel(InventoryManager inventoryManager, AlertManager alertManager,
                          Consumer<String> navigator, Runnable onThresholdChanged) {
        this.inventoryManager = inventoryManager;
        this.alertManager = alertManager;
        this.navigator = navigator;
        this.onThresholdChanged = onThresholdChanged;

        setLayout(new BorderLayout(0, 18));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        // Top section: KPI cards + Quick Action / Health Strip
        JPanel topContainer = new JPanel(new BorderLayout(0, 14));
        topContainer.setOpaque(false);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 5, 14, 0));
        kpiGrid.setOpaque(false);
        kpiGrid.setPreferredSize(new Dimension(0, 126));

        totalMedicinesCard = new Theme.AnimatedStatCard("Total Medicines", "Active catalog items", Theme.ACCENT_BLUE);
        totalUnitsCard = new Theme.AnimatedStatCard("Total Stock Units", "Units across all batches", Theme.PRIMARY_TEAL);
        lowStockCard = new Theme.AnimatedStatCard("Low-Stock Alerts", "At or below threshold", Theme.WARNING_ORANGE);
        expiredCard = new Theme.AnimatedStatCard("Expired Items", "Immediate removal needed", Theme.DANGER_RED);
        nearExpiryCard = new Theme.AnimatedStatCard("Expiring (30 Days)", "Monitor closely", new Color(217, 119, 6));

        totalMedicinesCard.setOnClick(() -> navigator.accept(MainFrame.NAV_INVENTORY));
        totalUnitsCard.setOnClick(() -> navigator.accept(MainFrame.NAV_TRANSACTIONS));
        lowStockCard.setOnClick(() -> navigator.accept(MainFrame.NAV_REPORTS));
        expiredCard.setOnClick(() -> navigator.accept(MainFrame.NAV_EXPIRY));
        nearExpiryCard.setOnClick(() -> navigator.accept(MainFrame.NAV_EXPIRY));

        kpiGrid.add(totalMedicinesCard);
        kpiGrid.add(totalUnitsCard);
        kpiGrid.add(lowStockCard);
        kpiGrid.add(expiredCard);
        kpiGrid.add(nearExpiryCard);

        topContainer.add(kpiGrid, BorderLayout.NORTH);

        // Quick Actions + Animated Health Bar Card
        Theme.RoundedPanel actionStrip = new Theme.RoundedPanel(14, Color.WHITE, Theme.BORDER_SUBTLE, true);
        actionStrip.setLayout(new BorderLayout(18, 0));
        actionStrip.setBorder(new EmptyBorder(12, 18, 12, 18));

        healthBarPanel = new HealthBarPanel();
        actionStrip.add(healthBarPanel, BorderLayout.CENTER);

        JPanel quickButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        quickButtons.setOpaque(false);

        thresholdBadgeLabel = new JLabel("Low-Stock Limit: " + alertManager.getLowStockThreshold());
        thresholdBadgeLabel.setFont(Theme.FONT_BODY_BOLD);
        thresholdBadgeLabel.setForeground(Theme.TEXT_SECONDARY);
        quickButtons.add(thresholdBadgeLabel);

        Theme.AnimatedButton thresholdBtn = Theme.AnimatedButton.subtle("Set Threshold");
        thresholdBtn.addActionListener(e -> promptThresholdChange());
        quickButtons.add(thresholdBtn);

        Theme.AnimatedButton addMedBtn = Theme.AnimatedButton.primary("+ Add Medicine");
        addMedBtn.addActionListener(e -> navigator.accept(MainFrame.NAV_ADD_MEDICINE));
        quickButtons.add(addMedBtn);

        Theme.AnimatedButton stockBtn = Theme.AnimatedButton.secondary("Stock Update");
        stockBtn.addActionListener(e -> navigator.accept(MainFrame.NAV_TRANSACTIONS));
        quickButtons.add(stockBtn);

        actionStrip.add(quickButtons, BorderLayout.EAST);
        topContainer.add(actionStrip, BorderLayout.SOUTH);

        add(topContainer, BorderLayout.NORTH);

        // Lower Split Section: Recent Transactions (Left) & Active Alerts Feed (Right)
        Theme.RoundedPanel txnCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        txnCard.setLayout(new BorderLayout(0, 12));
        txnCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel txnHeader = new JPanel(new BorderLayout());
        txnHeader.setOpaque(false);
        JLabel txnTitle = new JLabel("Recent Stock Transactions");
        txnTitle.setFont(Theme.FONT_SECTION);
        txnTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel txnSub = new JLabel("Latest purchases, sales, and inventory audits");
        txnSub.setFont(Theme.FONT_SMALL);
        txnSub.setForeground(Theme.TEXT_SECONDARY);
        JPanel txnTitles = new JPanel();
        txnTitles.setLayout(new BoxLayout(txnTitles, BoxLayout.Y_AXIS));
        txnTitles.setOpaque(false);
        txnTitles.add(txnTitle);
        txnTitles.add(txnSub);
        txnHeader.add(txnTitles, BorderLayout.WEST);

        Theme.AnimatedButton viewAllTxnBtn = Theme.AnimatedButton.subtle("View All");
        viewAllTxnBtn.addActionListener(e -> navigator.accept(MainFrame.NAV_TRANSACTIONS));
        txnHeader.add(viewAllTxnBtn, BorderLayout.EAST);
        txnCard.add(txnHeader, BorderLayout.NORTH);

        recentTxnModel = new DefaultTableModel(
                new String[]{"ID", "Medicine", "Type", "Qty", "Date & Time", "Notes"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        recentTxnTable = new JTable(recentTxnModel);
        JScrollPane txnScroll = new JScrollPane(recentTxnTable);
        Theme.styleTable(recentTxnTable, txnScroll);
        recentTxnTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        recentTxnTable.getColumnModel().getColumn(1).setPreferredWidth(160);
        recentTxnTable.getColumnModel().getColumn(2).setPreferredWidth(95);
        recentTxnTable.getColumnModel().getColumn(3).setPreferredWidth(55);
        recentTxnTable.getColumnModel().getColumn(4).setPreferredWidth(125);
        recentTxnTable.getColumnModel().getColumn(5).setPreferredWidth(210);
        recentTxnTable.setDefaultRenderer(Object.class, new TransactionCellRenderer());
        txnCard.add(txnScroll, BorderLayout.CENTER);

        // Alerts Feed Card
        Theme.RoundedPanel alertsCard = new Theme.RoundedPanel(16, Color.WHITE, Theme.BORDER_SUBTLE, true);
        alertsCard.setLayout(new BorderLayout(0, 12));
        alertsCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel alertHeader = new JPanel(new BorderLayout());
        alertHeader.setOpaque(false);
        JLabel alertTitle = new JLabel("Inventory Warnings & Alerts");
        alertTitle.setFont(Theme.FONT_SECTION);
        alertTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel alertSub = new JLabel("Auto-detected expiry and low-stock risks");
        alertSub.setFont(Theme.FONT_SMALL);
        alertSub.setForeground(Theme.TEXT_SECONDARY);
        JPanel alertTitles = new JPanel();
        alertTitles.setLayout(new BoxLayout(alertTitles, BoxLayout.Y_AXIS));
        alertTitles.setOpaque(false);
        alertTitles.add(alertTitle);
        alertTitles.add(alertSub);
        alertHeader.add(alertTitles, BorderLayout.WEST);

        Theme.AnimatedButton monitorBtn = Theme.AnimatedButton.subtle("Expiry Monitor");
        monitorBtn.addActionListener(e -> navigator.accept(MainFrame.NAV_EXPIRY));
        alertHeader.add(monitorBtn, BorderLayout.EAST);
        alertsCard.add(alertHeader, BorderLayout.NORTH);

        alertsModel = new DefaultListModel<>();
        JList<AlertManager.AlertItem> alertsList = new JList<>(alertsModel);
        alertsList.setBackground(Color.WHITE);
        alertsList.setCellRenderer(new AlertCellRenderer());
        JScrollPane alertScroll = new JScrollPane(alertsList);
        alertScroll.setBorder(new EmptyBorder(0, 0, 0, 0));
        alertScroll.getViewport().setBackground(Color.WHITE);
        alertsCard.add(alertScroll, BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, txnCard, alertsCard);
        splitPane.setResizeWeight(0.60);
        splitPane.setDividerSize(10);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);
        splitPane.setBackground(Theme.BG_APP);
        add(splitPane, BorderLayout.CENTER);
    }

    /**
     * Reloads live metrics, recent transactions, and warnings from MySQL and animates KPI cards.
     */
    public void refreshData() {
        thresholdBadgeLabel.setText("Low-Stock Limit: " + alertManager.getLowStockThreshold());
        try {
            List<Medicine> medicines = inventoryManager.getAllMedicines();
            List<Medicine> lowStock = alertManager.getLowStockMedicines(medicines);
            List<Medicine> expired = alertManager.getExpiredMedicines(medicines);
            List<Medicine> near30 = alertManager.getMedicinesExpiringWithin(medicines, 30);
            List<AlertManager.AlertItem> warnings = alertManager.generateWarnings(medicines);
            List<StockTransaction> recentTxns = inventoryManager.getRecentTransactions(12);

            int totalUnits = medicines.stream().mapToInt(Medicine::getQuantity).sum();
            double totalValue = medicines.stream().mapToDouble(Medicine::calculateTotalValue).sum();

            totalMedicinesCard.animateToValue(medicines.size(), String.format("Total value: $%,.2f", totalValue));
            totalUnitsCard.animateToValue(totalUnits, "Across " + medicines.size() + " batches");
            lowStockCard.animateToValue(lowStock.size(), "Threshold <= " + alertManager.getLowStockThreshold() + " units");
            expiredCard.animateToValue(expired.size(), expired.isEmpty() ? "No expired batches" : "Requires disposal");
            nearExpiryCard.animateToValue(near30.size(), "Within next 30 days");

            int healthyCount = (int) medicines.stream()
                    .filter(m -> !m.isExpired() && !m.isLowStock(alertManager.getLowStockThreshold()))
                    .count();
            healthBarPanel.animateDistribution(healthyCount, lowStock.size(), expired.size(), medicines.size());

            recentTxnModel.setRowCount(0);
            for (StockTransaction t : recentTxns) {
                recentTxnModel.addRow(new Object[]{
                        t.getTransactionId(),
                        t.getMedicineName(),
                        t.getTransactionType(),
                        t.getQuantity(),
                        t.getTransactionDate() != null ? t.getTransactionDate().format(TXN_FMT) : "",
                        t.getNotes()
                });
            }

            alertsModel.clear();
            if (warnings.isEmpty()) {
                alertsModel.addElement(new AlertManager.AlertItem(
                        AlertManager.AlertSeverity.LOW_STOCK,
                        "ALL CLEAR",
                        "Inventory Healthy",
                        "No expired, near-expiry, or low-stock medicines detected."
                ));
            } else {
                for (AlertManager.AlertItem item : warnings) {
                    alertsModel.addElement(item);
                }
            }
        } catch (Exception ex) {
            totalMedicinesCard.animateToValue(0, "Database disconnected");
            totalUnitsCard.animateToValue(0, "Check DB Settings");
            lowStockCard.animateToValue(0, "-");
            expiredCard.animateToValue(0, "-");
            nearExpiryCard.animateToValue(0, "-");
            recentTxnModel.setRowCount(0);
            alertsModel.clear();
            alertsModel.addElement(new AlertManager.AlertItem(
                    AlertManager.AlertSeverity.CRITICAL,
                    "DB ERROR",
                    "Cannot Load Live Data",
                    ex.getMessage()
            ));
        }
    }

    private void promptThresholdChange() {
        String current = String.valueOf(alertManager.getLowStockThreshold());
        String input = JOptionPane.showInputDialog(
                this,
                "Enter low-stock alert threshold (units):",
                current
        );
        if (input == null) {
            return;
        }
        try {
            int val = Integer.parseInt(input.trim());
            if (val < 0) {
                throw new NumberFormatException();
            }
            alertManager.setLowStockThreshold(val);
            Theme.showToast(this, "Low-stock threshold updated to " + val + " units.", Theme.PRIMARY_TEAL);
            if (onThresholdChanged != null) {
                onThresholdChanged.run();
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "Please enter a valid non-negative whole number.",
                    "Invalid Threshold",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Custom animated horizontal progress bar visualizing Healthy vs Low-Stock vs Expired batches.
     */
    private static class HealthBarPanel extends JPanel {
        private double targetHealthy = 1.0;
        private double targetLow = 0.0;
        private double targetExpired = 0.0;
        private double curHealthy = 0.0;
        private double curLow = 0.0;
        private double curExpired = 0.0;
        private String summaryText = "Inventory Health Overview";
        private Timer animTimer;

        HealthBarPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(320, 40));
        }

        void animateDistribution(int healthy, int low, int expired, int total) {
            if (total <= 0) {
                targetHealthy = 0;
                targetLow = 0;
                targetExpired = 0;
                summaryText = "No medicines registered yet";
            } else {
                targetHealthy = (double) healthy / total;
                targetLow = (double) low / total;
                targetExpired = (double) expired / total;
                summaryText = String.format("Stock Health: %d Healthy  |  %d Low Stock  |  %d Expired",
                        healthy, low, expired);
            }
            if (animTimer != null && animTimer.isRunning()) {
                animTimer.stop();
            }
            final double startH = curHealthy;
            final double startL = curLow;
            final double startE = curExpired;
            final int[] frame = {0};
            animTimer = new Timer(16, e -> {
                frame[0]++;
                double p = Theme.easeOutCubic((double) frame[0] / 24.0);
                curHealthy = startH + (targetHealthy - startH) * p;
                curLow = startL + (targetLow - startL) * p;
                curExpired = startE + (targetExpired - startE) * p;
                repaint();
                if (frame[0] >= 24) {
                    ((Timer) e.getSource()).stop();
                }
            });
            animTimer.start();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setFont(Theme.FONT_BODY_BOLD);
            g2.setColor(Theme.TEXT_PRIMARY);
            g2.drawString(summaryText, 0, 14);

            int barY = 23;
            int barH = 10;
            int barW = Math.max(80, getWidth() - 10);

            g2.setColor(new Color(226, 232, 240));
            g2.fillRoundRect(0, barY, barW, barH, 10, 10);

            int wHealthy = (int) Math.round(barW * curHealthy);
            int wLow = (int) Math.round(barW * curLow);
            int wExp = (int) Math.round(barW * curExpired);

            int x = 0;
            if (wHealthy > 0) {
                g2.setColor(Theme.PRIMARY_TEAL);
                g2.fillRoundRect(x, barY, wHealthy, barH, 8, 8);
                x += wHealthy;
            }
            if (wLow > 0) {
                g2.setColor(Theme.WARNING_ORANGE);
                g2.fillRoundRect(x, barY, Math.min(wLow, barW - x), barH, 6, 6);
                x += wLow;
            }
            if (wExp > 0 && x < barW) {
                g2.setColor(Theme.DANGER_RED);
                g2.fillRoundRect(x, barY, Math.min(wExp, barW - x), barH, 6, 6);
            }
            g2.dispose();
        }
    }

    private static class TransactionCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
            if (!isSelected) {
                lbl.setBackground(row % 2 == 0 ? Color.WHITE : Theme.TABLE_STRIPE);
                lbl.setForeground(Theme.TEXT_PRIMARY);
            }
            if (column == 2 && value != null) {
                String type = value.toString();
                lbl.setFont(Theme.FONT_BODY_BOLD);
                if (StockTransaction.TYPE_PURCHASE.equals(type)) {
                    lbl.setForeground(Theme.SUCCESS_GREEN);
                } else if (StockTransaction.TYPE_SALE.equals(type)) {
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

    private static class AlertCellRenderer implements ListCellRenderer<AlertManager.AlertItem> {
        @Override
        public Component getListCellRendererComponent(JList<? extends AlertManager.AlertItem> list,
                                                      AlertManager.AlertItem item, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            Color bg;
            Color badgeColor;
            if ("ALL CLEAR".equals(item.getTag())) {
                bg = Theme.SUCCESS_GREEN_SOFT;
                badgeColor = Theme.SUCCESS_GREEN;
            } else if (item.getSeverity() == AlertManager.AlertSeverity.CRITICAL) {
                bg = Theme.DANGER_RED_SOFT;
                badgeColor = Theme.DANGER_RED;
            } else if (item.getSeverity() == AlertManager.AlertSeverity.WARNING) {
                bg = Theme.WARNING_ORANGE_SOFT;
                badgeColor = Theme.WARNING_ORANGE;
            } else {
                bg = new Color(255, 247, 237);
                badgeColor = new Color(234, 88, 12);
            }

            JPanel wrapper = new JPanel(new BorderLayout());
            wrapper.setOpaque(false);
            wrapper.setBorder(new EmptyBorder(0, 0, 8, 2));

            Theme.RoundedPanel card = new Theme.RoundedPanel(12, bg, new Color(badgeColor.getRed(), badgeColor.getGreen(), badgeColor.getBlue(), 80), false);
            card.setLayout(new BorderLayout(8, 3));
            card.setBorder(new EmptyBorder(9, 12, 9, 12));

            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            JLabel titleLbl = new JLabel(item.getTitle());
            titleLbl.setFont(Theme.FONT_BODY_BOLD);
            titleLbl.setForeground(Theme.TEXT_PRIMARY);

            JLabel tagLbl = new JLabel(item.getTag());
            tagLbl.setFont(Theme.FONT_SMALL);
            tagLbl.setForeground(badgeColor);
            tagLbl.setFont(tagLbl.getFont().deriveFont(java.awt.Font.BOLD));

            top.add(titleLbl, BorderLayout.WEST);
            top.add(Box.createHorizontalStrut(8), BorderLayout.CENTER);
            top.add(tagLbl, BorderLayout.EAST);

            JLabel msgLbl = new JLabel(item.getMessage());
            msgLbl.setFont(Theme.FONT_SMALL);
            msgLbl.setForeground(Theme.TEXT_SECONDARY);

            card.add(top, BorderLayout.NORTH);
            card.add(msgLbl, BorderLayout.SOUTH);
            wrapper.add(card, BorderLayout.CENTER);
            return wrapper;
        }
    }
}
