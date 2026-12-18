package gui;

import manager.InventoryManager;
import model.Medicine;
import model.Supplier;
import utils.MediStockException;
import utils.ValidationUtils;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.List;

/**
 * Validated form panel for registering new medicines into the MySQL database.
 */
public class AddMedicinePanel extends JPanel {
    private static final String[] CATEGORIES = {
            "Analgesic", "Antibiotic", "Antidiabetic", "Antihistamine", "Antacid",
            "Cardiovascular", "Dermatology", "Gastrointestinal", "Ophthalmic",
            "Pain Relief", "Respiratory", "Supplement", "Vitamins"
    };

    private static final String[] MEDICINE_TYPES = {
            "Tablet", "Capsule", "Syrup", "Injection", "Ointment", "Drops", "Inhaler", "Powder", "Gel"
    };

    private final InventoryManager inventoryManager;
    private final Runnable onMedicineAdded;
    private final Runnable onOpenSuppliers;

    private JTextField nameField;
    private JTextField manufacturerField;
    private JComboBox<String> categoryBox;
    private JComboBox<String> typeBox;
    private JTextField priceField;
    private JTextField quantityField;
    private JTextField batchField;
    private JTextField expiryField;
    private JComboBox<Supplier> supplierBox;

    public AddMedicinePanel(InventoryManager inventoryManager, Runnable onMedicineAdded, Runnable onOpenSuppliers) {
        this.inventoryManager = inventoryManager;
        this.onMedicineAdded = onMedicineAdded;
        this.onOpenSuppliers = onOpenSuppliers;

        setLayout(new BorderLayout(0, 18));
        setBackground(Theme.BG_APP);
        setBorder(new EmptyBorder(20, 24, 24, 24));

        initComponents();
    }

    private void initComponents() {
        Theme.RoundedPanel formCard = new Theme.RoundedPanel(18, Color.WHITE, Theme.BORDER_SUBTLE, true);
        formCard.setLayout(new BorderLayout(0, 18));
        formCard.setBorder(new EmptyBorder(24, 28, 24, 28));

        // Card header
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        JLabel title = new JLabel("Register New Medicine");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("All fields are validated before saving. Initial stock > 0 automatically records a PURCHASE transaction.");
        subtitle.setFont(Theme.FONT_SUBTITLE);
        subtitle.setForeground(Theme.TEXT_SECONDARY);
        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        formCard.add(header, BorderLayout.NORTH);

        // Two-column form grid
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 12, 10, 12);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 0.5;

        nameField = Theme.createTextField(22);
        manufacturerField = Theme.createTextField(22);
        categoryBox = Theme.createComboBox(new JComboBox<>(CATEGORIES));
        categoryBox.setEditable(true);
        typeBox = Theme.createComboBox(new JComboBox<>(MEDICINE_TYPES));
        priceField = Theme.createTextField(22);
        quantityField = Theme.createTextField(22);
        batchField = Theme.createTextField(22);
        expiryField = Theme.createTextField(22);
        expiryField.setText(LocalDate.now().plusYears(1).toString());

        supplierBox = Theme.createComboBox(new JComboBox<>());

        addFieldPair(grid, gbc, 0, 0, "Medicine Name *", nameField);
        addFieldPair(grid, gbc, 1, 0, "Manufacturer *", manufacturerField);
        addFieldPair(grid, gbc, 0, 1, "Category *", categoryBox);
        addFieldPair(grid, gbc, 1, 1, "Medicine Type *", typeBox);
        addFieldPair(grid, gbc, 0, 2, "Unit Price ($) *", priceField);
        addFieldPair(grid, gbc, 1, 2, "Initial Quantity *", quantityField);
        addFieldPair(grid, gbc, 0, 3, "Batch Number *", batchField);

        // Expiry date + quick preset pills
        JPanel expiryPanel = new JPanel(new BorderLayout(8, 0));
        expiryPanel.setOpaque(false);
        expiryPanel.add(expiryField, BorderLayout.CENTER);
        JPanel presetRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        presetRow.setOpaque(false);
        presetRow.add(createDatePresetButton("+6M", 6));
        presetRow.add(createDatePresetButton("+1Y", 12));
        presetRow.add(createDatePresetButton("+2Y", 24));
        expiryPanel.add(presetRow, BorderLayout.EAST);
        addFieldPair(grid, gbc, 1, 3, "Expiry Date (YYYY-MM-DD) *", expiryPanel);

        // Supplier row with quick link
        JPanel supplierPanel = new JPanel(new BorderLayout(8, 0));
        supplierPanel.setOpaque(false);
        supplierPanel.add(supplierBox, BorderLayout.CENTER);
        Theme.AnimatedButton manageSupBtn = Theme.AnimatedButton.subtle("+ Supplier");
        manageSupBtn.setPreferredSize(new Dimension(112, 38));
        manageSupBtn.addActionListener(e -> {
            if (onOpenSuppliers != null) onOpenSuppliers.run();
        });
        supplierPanel.add(manageSupBtn, BorderLayout.EAST);
        addFieldPair(grid, gbc, 0, 4, "Supplier *", supplierPanel);

        JPanel hintBox = new Theme.RoundedPanel(12, Theme.ACCENT_BLUE_SOFT, Theme.BORDER_SUBTLE, false);
        hintBox.setLayout(new BorderLayout());
        hintBox.setBorder(new EmptyBorder(10, 14, 10, 14));
        JLabel hintLbl = new JLabel("Tip: Batch number + medicine name must be unique in inventory.");
        hintLbl.setFont(Theme.FONT_SMALL);
        hintLbl.setForeground(Theme.ACCENT_BLUE_DARK);
        hintBox.add(hintLbl, BorderLayout.CENTER);
        gbc.gridx = 1;
        gbc.gridy = 4;
        gbc.anchor = GridBagConstraints.SOUTH;
        grid.add(hintBox, gbc);

        formCard.add(grid, BorderLayout.CENTER);

        // Footer buttons
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        footer.setOpaque(false);

        Theme.AnimatedButton clearBtn = Theme.AnimatedButton.subtle("Clear Form");
        clearBtn.addActionListener(e -> resetForm());
        footer.add(clearBtn);

        Theme.AnimatedButton saveBtn = Theme.AnimatedButton.primary("Save Medicine");
        saveBtn.addActionListener(e -> saveMedicine());
        footer.add(saveBtn);

        formCard.add(footer, BorderLayout.SOUTH);
        add(formCard, BorderLayout.NORTH);
    }

    private Theme.AnimatedButton createDatePresetButton(String label, int monthsToAdd) {
        Theme.AnimatedButton btn = Theme.AnimatedButton.subtle(label);
        btn.setBorder(new EmptyBorder(6, 10, 6, 10));
        btn.setPreferredSize(new Dimension(52, 38));
        btn.addActionListener(e -> expiryField.setText(LocalDate.now().plusMonths(monthsToAdd).toString()));
        return btn;
    }

    private void addFieldPair(JPanel grid, GridBagConstraints gbc, int col, int row, String label, Component input) {
        JPanel container = new JPanel();
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setOpaque(false);

        JLabel lbl = Theme.createFieldLabel(label);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        container.add(lbl);
        container.add(Box.createVerticalStrut(6));

        if (input instanceof javax.swing.JComponent) {
            ((javax.swing.JComponent) input).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        container.add(input);

        gbc.gridx = col;
        gbc.gridy = row;
        grid.add(container, gbc);
    }

    /**
     * Reloads suppliers from MySQL for the supplier dropdown.
     */
    public void refreshData() {
        try {
            Supplier selected = (Supplier) supplierBox.getSelectedItem();
            List<Supplier> suppliers = inventoryManager.getAllSuppliers();
            supplierBox.removeAllItems();
            for (Supplier s : suppliers) {
                supplierBox.addItem(s);
                if (selected != null && s.getSupplierId() == selected.getSupplierId()) {
                    supplierBox.setSelectedItem(s);
                }
            }
        } catch (MediStockException ex) {
            // Silently ignore if DB isn't connected yet; error surfaces on save
        }
    }

    private void saveMedicine() {
        try {
            String name = ValidationUtils.requireNonEmpty(nameField.getText(), "Medicine Name");
            String manufacturer = ValidationUtils.requireNonEmpty(manufacturerField.getText(), "Manufacturer");
            Object catObj = categoryBox.getEditor().getItem();
            String category = ValidationUtils.requireNonEmpty(catObj != null ? catObj.toString() : "", "Category");
            Object typeObj = typeBox.getSelectedItem();
            String type = ValidationUtils.requireNonEmpty(typeObj != null ? typeObj.toString() : "", "Medicine Type");
            double price = ValidationUtils.parseValidPrice(priceField.getText(), "Unit Price");
            int qty = ValidationUtils.parseValidQuantity(quantityField.getText(), "Initial Quantity", 0);
            String batch = ValidationUtils.requireNonEmpty(batchField.getText(), "Batch Number");
            LocalDate expiry = ValidationUtils.parseStrictDate(expiryField.getText(), "Expiry Date");

            if (expiry.isBefore(LocalDate.now())) {
                throw new MediStockException("Expiry date cannot be in the past when adding a new medicine.");
            }

            Supplier supplier = (Supplier) supplierBox.getSelectedItem();
            if (supplier == null) {
                throw new MediStockException("Please select a supplier (add one in Suppliers if none exist).");
            }

            Medicine med = new Medicine(
                    0, name, manufacturer, category, price, qty, expiry, type, batch, supplier.getSupplierId()
            );
            int id = inventoryManager.addMedicine(med);

            resetForm();
            Theme.showToast(this, "Medicine '" + name + "' saved (ID #" + id + ").", Theme.PRIMARY_TEAL);
            if (onMedicineAdded != null) {
                onMedicineAdded.run();
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Unable to Save Medicine", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void resetForm() {
        nameField.setText("");
        manufacturerField.setText("");
        priceField.setText("");
        quantityField.setText("");
        batchField.setText("");
        expiryField.setText(LocalDate.now().plusYears(1).toString());
        if (categoryBox.getItemCount() > 0) categoryBox.setSelectedIndex(0);
        if (typeBox.getItemCount() > 0) typeBox.setSelectedIndex(0);
        nameField.requestFocusInWindow();
    }
}
