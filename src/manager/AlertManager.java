package manager;

import model.Medicine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Monitors inventory health by detecting low-stock items, expired medicines,
 * and medicines nearing expiry within configurable day windows.
 */
public class AlertManager {
    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 10;

    private int lowStockThreshold;

    public AlertManager() {
        this.lowStockThreshold = DEFAULT_LOW_STOCK_THRESHOLD;
    }

    public AlertManager(int lowStockThreshold) {
        setLowStockThreshold(lowStockThreshold);
    }

    public int getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(int lowStockThreshold) {
        if (lowStockThreshold < 0) {
            throw new IllegalArgumentException("Low stock threshold cannot be negative.");
        }
        this.lowStockThreshold = lowStockThreshold;
    }

    /**
     * Returns medicines whose quantity is at or below the configured low-stock threshold.
     */
    public List<Medicine> getLowStockMedicines(List<Medicine> medicines) {
        if (medicines == null) {
            return new ArrayList<>();
        }
        return medicines.stream()
                .filter(m -> m.isLowStock(lowStockThreshold))
                .sorted(Comparator.comparingInt(Medicine::getQuantity))
                .collect(Collectors.toList());
    }

    /**
     * Returns medicines that have already passed their expiry date.
     */
    public List<Medicine> getExpiredMedicines(List<Medicine> medicines) {
        if (medicines == null) {
            return new ArrayList<>();
        }
        return medicines.stream()
                .filter(Medicine::isExpired)
                .sorted(Comparator.comparing(Medicine::getExpiryDate))
                .collect(Collectors.toList());
    }

    /**
     * Returns non-expired medicines expiring within the specified number of days (inclusive).
     */
    public List<Medicine> getMedicinesExpiringWithin(List<Medicine> medicines, int days) {
        if (medicines == null) {
            return new ArrayList<>();
        }
        return medicines.stream()
                .filter(m -> m.isExpiringWithinDays(days))
                .sorted(Comparator.comparing(Medicine::getExpiryDate))
                .collect(Collectors.toList());
    }

    /**
     * Returns medicines expiring strictly in a bucket: (minExclusiveDays, maxInclusiveDays].
     */
    public List<Medicine> getMedicinesExpiringInRange(List<Medicine> medicines, int minExclusiveDays, int maxInclusiveDays) {
        if (medicines == null) {
            return new ArrayList<>();
        }
        return medicines.stream()
                .filter(m -> {
                    long days = m.daysUntilExpiry();
                    return days > minExclusiveDays && days <= maxInclusiveDays;
                })
                .sorted(Comparator.comparing(Medicine::getExpiryDate))
                .collect(Collectors.toList());
    }

    /**
     * Generates human-readable warning entries ordered by severity (Expired > Near Expiry > Low Stock).
     */
    public List<AlertItem> generateWarnings(List<Medicine> medicines) {
        List<AlertItem> alerts = new ArrayList<>();
        if (medicines == null) {
            return alerts;
        }

        for (Medicine m : getExpiredMedicines(medicines)) {
            alerts.add(new AlertItem(
                    AlertSeverity.CRITICAL,
                    "EXPIRED",
                    m.getName() + " (" + m.getBatchNumber() + ")",
                    "Expired " + Math.abs(m.daysUntilExpiry()) + " day(s) ago on " + m.getExpiryDate()
                            + " — Qty on hand: " + m.getQuantity()
            ));
        }

        for (Medicine m : getMedicinesExpiringWithin(medicines, 30)) {
            alerts.add(new AlertItem(
                    AlertSeverity.WARNING,
                    "EXPIRING SOON",
                    m.getName() + " (" + m.getBatchNumber() + ")",
                    "Expires in " + m.daysUntilExpiry() + " day(s) on " + m.getExpiryDate()
                            + " — Qty: " + m.getQuantity()
            ));
        }

        for (Medicine m : getLowStockMedicines(medicines)) {
            String title = m.getName() + " (" + m.getBatchNumber() + ")";
            String msg = m.getQuantity() == 0
                    ? "Out of stock! Immediate restock required."
                    : "Only " + m.getQuantity() + " unit(s) remaining (threshold: " + lowStockThreshold + ").";
            alerts.add(new AlertItem(
                    m.getQuantity() == 0 ? AlertSeverity.CRITICAL : AlertSeverity.LOW_STOCK,
                    m.getQuantity() == 0 ? "OUT OF STOCK" : "LOW STOCK",
                    title,
                    msg
            ));
        }

        return alerts;
    }

    public enum AlertSeverity {
        CRITICAL,
        WARNING,
        LOW_STOCK
    }

    public static class AlertItem {
        private final AlertSeverity severity;
        private final String tag;
        private final String title;
        private final String message;

        public AlertItem(AlertSeverity severity, String tag, String title, String message) {
            this.severity = severity;
            this.tag = tag;
            this.title = title;
            this.message = message;
        }

        public AlertSeverity getSeverity() {
            return severity;
        }

        public String getTag() {
            return tag;
        }

        public String getTitle() {
            return title;
        }

        public String getMessage() {
            return message;
        }
    }
}
