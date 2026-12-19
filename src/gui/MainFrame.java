package gui;

import database.DBConnection;
import manager.AlertManager;
import manager.InventoryManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Main application window featuring an animated sliding-indicator sidebar,
 * horizontal slide+fade view transitions, live MySQL status badge, and DB config modal.
 */
public class MainFrame extends JFrame {
    public static final String NAV_DASHBOARD = "Dashboard";
    public static final String NAV_INVENTORY = "Medicine Inventory";
    public static final String NAV_ADD_MEDICINE = "Add Medicine";
    public static final String NAV_SUPPLIERS = "Suppliers";
    public static final String NAV_TRANSACTIONS = "Stock Transactions";
    public static final String NAV_EXPIRY = "Expiry Monitoring";
    public static final String NAV_REPORTS = "Reports";
    public static final String NAV_EXIT = "Exit";

    private final InventoryManager inventoryManager;
    private final AlertManager alertManager;

    private final Map<String, JPanel> views = new LinkedHashMap<>();
    private final Map<String, SidebarNavButton> navButtons = new LinkedHashMap<>();

    private Theme.SlideTransitionPanel contentViewport;
    private AnimatedSidebarPanel sidebarPanel;

    private JLabel headerTitleLabel;
    private JLabel headerSubtitleLabel;
    private Theme.AnimatedButton dbStatusButton;

    private DashboardPanel dashboardPanel;
    private MedicinePanel medicinePanel;
    private AddMedicinePanel addMedicinePanel;
    private SupplierPanel supplierPanel;
    private TransactionPanel transactionPanel;
    private ExpiryPanel expiryPanel;
    private ReportsPanel reportsPanel;

    private String currentView = NAV_DASHBOARD;

    public MainFrame() {
        this(true);
    }

    public MainFrame(boolean promptOnOfflineStartup) {
        this.inventoryManager = new InventoryManager();
        this.alertManager = new AlertManager();

        setTitle("MediStock — Medical Store Inventory Management System");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        Rectangle usableBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(1340, usableBounds.width);
        int height = Math.min(820, usableBounds.height);
        setMinimumSize(new Dimension(Math.min(1024, width), Math.min(640, height)));
        setSize(width, height);
        setLocation(
                usableBounds.x + (usableBounds.width - width) / 2,
                usableBounds.y + (usableBounds.height - height) / 2
        );

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmExit();
            }
        });

        initUI();
        refreshAllPanels();
        if (promptOnOfflineStartup) {
            checkConnectionOnStartup();
        }
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_APP);

        // Left Animated Sidebar
        sidebarPanel = new AnimatedSidebarPanel();
        root.add(sidebarPanel, BorderLayout.WEST);

        // Right Workspace: Top Header + Animated Slide Viewport
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(Theme.BG_APP);
        workspace.add(buildTopHeader(), BorderLayout.NORTH);

        contentViewport = new Theme.SlideTransitionPanel();
        buildViews();
        contentViewport.showImmediate(dashboardPanel);
        workspace.add(contentViewport, BorderLayout.CENTER);

        root.add(workspace, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildTopHeader() {
        JPanel header = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(Theme.BORDER_SUBTLE);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        header.setBackground(Color.WHITE);
        header.setBorder(new EmptyBorder(14, 24, 14, 24));

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);

        headerTitleLabel = new JLabel(NAV_DASHBOARD);
        headerTitleLabel.setFont(Theme.FONT_TITLE);
        headerTitleLabel.setForeground(Theme.TEXT_PRIMARY);

        headerSubtitleLabel = new JLabel("Real-time overview of clinic medicines, stock units, and expiry surveillance");
        headerSubtitleLabel.setFont(Theme.FONT_SUBTITLE);
        headerSubtitleLabel.setForeground(Theme.TEXT_SECONDARY);

        titles.add(headerTitleLabel);
        titles.add(Box.createVerticalStrut(2));
        titles.add(headerSubtitleLabel);
        header.add(titles, BorderLayout.WEST);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        controls.setOpaque(false);

        dbStatusButton = Theme.AnimatedButton.subtle("Checking MySQL...");
        dbStatusButton.addActionListener(e -> openDbSettingsDialog());
        controls.add(dbStatusButton);

        Theme.AnimatedButton refreshAllBtn = Theme.AnimatedButton.primary("Sync All");
        refreshAllBtn.addActionListener(e -> {
            refreshAllPanels();
            Theme.showToast(this, "All views synchronized with MySQL.", Theme.PRIMARY_TEAL);
        });
        controls.add(refreshAllBtn);

        header.add(controls, BorderLayout.EAST);
        return header;
    }

    private void buildViews() {
        Runnable globalRefresh = this::refreshAllPanels;

        dashboardPanel = new DashboardPanel(inventoryManager, alertManager, this::navigateTo, globalRefresh);
        medicinePanel = new MedicinePanel(inventoryManager, alertManager, globalRefresh);
        addMedicinePanel = new AddMedicinePanel(inventoryManager, () -> {
            refreshAllPanels();
            navigateTo(NAV_INVENTORY);
        }, () -> navigateTo(NAV_SUPPLIERS));
        supplierPanel = new SupplierPanel(inventoryManager, globalRefresh);
        transactionPanel = new TransactionPanel(inventoryManager, globalRefresh);
        expiryPanel = new ExpiryPanel(inventoryManager, alertManager);
        reportsPanel = new ReportsPanel(inventoryManager, alertManager);

        views.put(NAV_DASHBOARD, dashboardPanel);
        views.put(NAV_INVENTORY, medicinePanel);
        views.put(NAV_ADD_MEDICINE, addMedicinePanel);
        views.put(NAV_SUPPLIERS, supplierPanel);
        views.put(NAV_TRANSACTIONS, transactionPanel);
        views.put(NAV_EXPIRY, expiryPanel);
        views.put(NAV_REPORTS, reportsPanel);
    }

    public void navigateTo(String navKey) {
        if (NAV_EXIT.equals(navKey)) {
            confirmExit();
            return;
        }
        JPanel target = views.get(navKey);
        if (target == null) return;

        currentView = navKey;
        updateHeaderForView(navKey);
        sidebarPanel.setActiveButton(navKey);
        refreshView(navKey);
        contentViewport.slideTo(target);
    }

    private void updateHeaderForView(String navKey) {
        headerTitleLabel.setText(navKey);
        switch (navKey) {
            case NAV_DASHBOARD:
                headerSubtitleLabel.setText("Real-time overview of clinic medicines, stock units, and expiry surveillance");
                break;
            case NAV_INVENTORY:
                headerSubtitleLabel.setText("Search, filter, inspect, update, and manage medicine batches");
                break;
            case NAV_ADD_MEDICINE:
                headerSubtitleLabel.setText("Register new medicine stock with full input validation and supplier linkage");
                break;
            case NAV_SUPPLIERS:
                headerSubtitleLabel.setText("Maintain pharmaceutical supplier contacts and referential integrity");
                break;
            case NAV_TRANSACTIONS:
                headerSubtitleLabel.setText("Record purchases, sales, and stock audits with atomic transaction logging");
                break;
            case NAV_EXPIRY:
                headerSubtitleLabel.setText("Track expired items and batches expiring within 30, 60, and 90 days");
                break;
            case NAV_REPORTS:
                headerSubtitleLabel.setText("Generate operational inventory, low-stock, expiry, and transaction CSV reports");
                break;
            default:
                headerSubtitleLabel.setText("MediStock Medical Inventory Management System");
        }
    }

    private void refreshView(String navKey) {
        switch (navKey) {
            case NAV_DASHBOARD:
                dashboardPanel.refreshData();
                break;
            case NAV_INVENTORY:
                medicinePanel.refreshData();
                break;
            case NAV_ADD_MEDICINE:
                addMedicinePanel.refreshData();
                break;
            case NAV_SUPPLIERS:
                supplierPanel.refreshData();
                break;
            case NAV_TRANSACTIONS:
                transactionPanel.refreshData();
                break;
            case NAV_EXPIRY:
                expiryPanel.refreshData();
                break;
            case NAV_REPORTS:
                reportsPanel.refreshData();
                break;
            default:
                break;
        }
    }

    public void refreshAllPanels() {
        updateDbStatusBadge();
        dashboardPanel.refreshData();
        medicinePanel.refreshData();
        addMedicinePanel.refreshData();
        supplierPanel.refreshData();
        transactionPanel.refreshData();
        expiryPanel.refreshData();
        reportsPanel.refreshData();
    }

    private void updateDbStatusBadge() {
        boolean connected = DBConnection.testConnection();
        if (connected) {
            dbStatusButton.setText("MySQL Connected");
            dbStatusButton.setColors(Theme.SUCCESS_GREEN_SOFT, new Color(187, 247, 208), Theme.SUCCESS_GREEN);
        } else {
            dbStatusButton.setText("MySQL Offline (Configure)");
            dbStatusButton.setColors(Theme.DANGER_RED_SOFT, new Color(254, 202, 202), Theme.DANGER_RED);
        }
    }

    private void checkConnectionOnStartup() {
        SwingUtilities.invokeLater(() -> {
            if (!DBConnection.testConnection()) {
                int choice = JOptionPane.showConfirmDialog(
                        this,
                        "Could not connect to MySQL database '" + DBConnection.getDatabase() + "' on "
                                + DBConnection.getHost() + ":" + DBConnection.getPort() + ".\n\n"
                                + "Ensure MySQL Server is running and db.properties has the correct username and password.\n"
                                + "Maven resolves the MySQL Connector/J dependency for the application.\n\n"
                                + "Would you like to configure your MySQL credentials now?",
                        "MySQL Connection Required",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (choice == JOptionPane.YES_OPTION) {
                    openDbSettingsDialog();
                }
            }
        });
    }

    private void openDbSettingsDialog() {
        JDialog dialog = new JDialog(this, "MySQL Database Configuration", true);
        dialog.setLayout(new BorderLayout(0, 12));
        dialog.getContentPane().setBackground(Color.WHITE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(new EmptyBorder(18, 22, 8, 22));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField hostField = Theme.createTextField(18);
        hostField.setText(DBConnection.getHost());
        JTextField portField = Theme.createTextField(18);
        portField.setText(DBConnection.getPort());
        JTextField dbField = Theme.createTextField(18);
        dbField.setText(DBConnection.getDatabase());
        JTextField userField = Theme.createTextField(18);
        userField.setText(DBConnection.getUsername());
        JPasswordField passField = new JPasswordField(DBConnection.getPassword(), 18);
        passField.setFont(Theme.FONT_BODY);
        passField.setPreferredSize(new Dimension(220, 38));

        addFormRow(form, gbc, 0, "MySQL Host:", hostField);
        addFormRow(form, gbc, 1, "Port:", portField);
        addFormRow(form, gbc, 2, "Database Name:", dbField);
        addFormRow(form, gbc, 3, "Username:", userField);
        addFormRow(form, gbc, 4, "Password:", passField);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        buttons.setBackground(Color.WHITE);

        Theme.AnimatedButton cancelBtn = Theme.AnimatedButton.subtle("Close");
        cancelBtn.addActionListener(e -> dialog.dispose());

        Theme.AnimatedButton saveBtn = Theme.AnimatedButton.primary("Save & Test Connection");
        saveBtn.addActionListener(e -> {
            try {
                DBConnection.saveConfig(
                        hostField.getText(),
                        portField.getText(),
                        dbField.getText(),
                        userField.getText(),
                        new String(passField.getPassword())
                );
                if (DBConnection.testConnection()) {
                    dialog.dispose();
                    refreshAllPanels();
                    Theme.showToast(this, "Connected to MySQL successfully!", Theme.SUCCESS_GREEN);
                } else {
                    updateDbStatusBadge();
                    JOptionPane.showMessageDialog(dialog,
                            "Settings saved, but connection failed.\n" +
                            "Verify the MySQL service, 'medistock' database, username, and password.",
                            "Connection Failed",
                            JOptionPane.ERROR_MESSAGE);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog,
                        "Could not save configuration: " + ex.getMessage(),
                        "Save Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        });

        buttons.add(cancelBtn);
        buttons.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String label, Component comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        panel.add(Theme.createFieldLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(comp, gbc);
    }

    private void confirmExit() {
        int res = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to exit MediStock?",
                "Exit Application",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (res == JOptionPane.YES_OPTION) {
            dispose();
            System.exit(0);
        }
    }

    /**
     * Left navigation sidebar with gradient backdrop, brand logo, and an animated
     * sliding active indicator pill.
     */
    private class AnimatedSidebarPanel extends JPanel {
        private double indicatorY = -1;
        private double targetIndicatorY = -1;
        private Timer slideTimer;
        private final JPanel navContainer;

        AnimatedSidebarPanel() {
            setPreferredSize(new Dimension(246, 0));
            setLayout(new BorderLayout());
            setOpaque(true);

            // Brand header
            JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
            brand.setOpaque(false);
            brand.setBorder(new EmptyBorder(22, 18, 22, 18));

            JPanel logoCanvas = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Theme.drawMedicalLogo((Graphics2D) g, 0, 0, 38);
                }
            };
            logoCanvas.setOpaque(false);
            logoCanvas.setPreferredSize(new Dimension(38, 38));
            brand.add(logoCanvas);

            JPanel brandText = new JPanel();
            brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
            brandText.setOpaque(false);
            JLabel appName = new JLabel("MediStock");
            appName.setFont(Theme.FONT_BRAND);
            appName.setForeground(Color.WHITE);
            JLabel tagline = new JLabel("Clinic Inventory Suite");
            tagline.setFont(Theme.FONT_SMALL);
            tagline.setForeground(new Color(148, 184, 214));
            brandText.add(appName);
            brandText.add(tagline);
            brand.add(brandText);

            add(brand, BorderLayout.NORTH);

            // Navigation items container
            navContainer = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (indicatorY >= 0) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int w = getWidth();
                        int y = (int) Math.round(indicatorY);
                        int h = 42;

                        // Soft glowing pill background
                        g2.setColor(new Color(20, 184, 166, 48));
                        g2.fillRoundRect(12, y, w - 24, h, 12, 12);

                        // Crisp teal left bar
                        g2.setColor(Theme.PRIMARY_TEAL_BRIGHT);
                        g2.fillRoundRect(12, y + 7, 4, h - 14, 4, 4);
                        g2.dispose();
                    }
                }
            };
            navContainer.setLayout(new BoxLayout(navContainer, BoxLayout.Y_AXIS));
            navContainer.setOpaque(false);
            navContainer.setBorder(new EmptyBorder(6, 0, 12, 0));

            String[] items = {
                    NAV_DASHBOARD, NAV_INVENTORY, NAV_ADD_MEDICINE, NAV_SUPPLIERS,
                    NAV_TRANSACTIONS, NAV_EXPIRY, NAV_REPORTS
            };
            for (int i = 0; i < items.length; i++) {
                String key = items[i];
                SidebarNavButton btn = new SidebarNavButton(key, i);
                navButtons.put(key, btn);
                navContainer.add(btn);
                navContainer.add(Box.createVerticalStrut(4));
            }

            navContainer.add(Box.createVerticalGlue());

            SidebarNavButton exitBtn = new SidebarNavButton(NAV_EXIT, 7);
            navButtons.put(NAV_EXIT, exitBtn);
            navContainer.add(exitBtn);
            navContainer.add(Box.createVerticalStrut(14));

            add(navContainer, BorderLayout.CENTER);
            setActiveButton(NAV_DASHBOARD);
        }

        void setActiveButton(String key) {
            for (Map.Entry<String, SidebarNavButton> entry : navButtons.entrySet()) {
                entry.getValue().setActive(entry.getKey().equals(key));
            }
            SidebarNavButton targetBtn = navButtons.get(key);
            if (targetBtn == null) return;

            SwingUtilities.invokeLater(() -> {
                double destY = targetBtn.getY();
                if (destY <= 0 && targetBtn.getHeight() == 0) {
                    return;
                }
                if (indicatorY < 0) {
                    indicatorY = destY;
                    targetIndicatorY = destY;
                    navContainer.repaint();
                    return;
                }
                if (slideTimer != null && slideTimer.isRunning()) {
                    slideTimer.stop();
                }
                final double startY = indicatorY;
                targetIndicatorY = destY;
                final int[] frame = {0};
                slideTimer = new Timer(14, e -> {
                    frame[0]++;
                    double p = Theme.easeOutCubic((double) frame[0] / 14.0);
                    indicatorY = startY + (targetIndicatorY - startY) * p;
                    navContainer.repaint();
                    if (frame[0] >= 14) {
                        indicatorY = targetIndicatorY;
                        ((Timer) e.getSource()).stop();
                    }
                });
                slideTimer.start();
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            GradientPaint gp = new GradientPaint(
                    0, 0, Theme.BG_SIDEBAR,
                    0, getHeight(), Theme.BG_SIDEBAR_DARK
            );
            g2.setPaint(gp);
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }

    /**
     * Custom vector-icon sidebar navigation button with smooth hover transitions.
     */
    private class SidebarNavButton extends JButton {
        private final String navKey;
        private final int iconIndex;
        private boolean active = false;
        private double hoverAlpha = 0.0;
        private boolean hovered = false;
        private Timer hoverTimer;

        SidebarNavButton(String navKey, int iconIndex) {
            super(navKey);
            this.navKey = navKey;
            this.iconIndex = iconIndex;

            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setPreferredSize(new Dimension(246, 42));
            setHorizontalAlignment(LEFT);
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setForeground(new Color(203, 213, 225));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(0, 52, 0, 16));

            hoverTimer = new Timer(16, e -> {
                double target = hovered ? 1.0 : 0.0;
                double step = 0.16;
                if (Math.abs(hoverAlpha - target) <= step) {
                    hoverAlpha = target;
                    ((Timer) e.getSource()).stop();
                } else {
                    hoverAlpha += hovered ? step : -step;
                }
                repaint();
            });

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    if (!hoverTimer.isRunning()) hoverTimer.start();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    if (!hoverTimer.isRunning()) hoverTimer.start();
                }
            });

            addActionListener(e -> navigateTo(navKey));
        }

        void setActive(boolean active) {
            this.active = active;
            setForeground(active ? Color.WHITE : new Color(190, 210, 228));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (!active && hoverAlpha > 0.01) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (hoverAlpha * 0.65)));
                Color hoverFill = NAV_EXIT.equals(navKey)
                        ? new Color(185, 28, 28, 120)
                        : Theme.BG_SIDEBAR_HOVER;
                g2.setColor(hoverFill);
                g2.fillRoundRect(12, 0, getWidth() - 24, getHeight(), 12, 12);
                g2.setComposite(AlphaComposite.SrcOver);
            }

            drawNavIcon(g2, 26, (getHeight() - 16) / 2, active ? Theme.PRIMARY_TEAL_BRIGHT : getForeground());
            g2.dispose();
            super.paintComponent(g);
        }

        private void drawNavIcon(Graphics2D g2, int x, int y, Color color) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (iconIndex) {
                case 0: // Dashboard 4-grid
                    g2.drawRoundRect(x, y, 6, 6, 2, 2);
                    g2.drawRoundRect(x + 9, y, 6, 6, 2, 2);
                    g2.drawRoundRect(x, y + 9, 6, 6, 2, 2);
                    g2.drawRoundRect(x + 9, y + 9, 6, 6, 2, 2);
                    break;
                case 1: // Medicine Inventory box
                    g2.drawRoundRect(x + 1, y + 2, 14, 12, 3, 3);
                    g2.drawLine(x + 1, y + 6, x + 15, y + 6);
                    g2.drawLine(x + 8, y + 8, x + 8, y + 12);
                    g2.drawLine(x + 6, y + 10, x + 10, y + 10);
                    break;
                case 2: // Add Medicine plus circle
                    g2.drawOval(x + 1, y + 1, 14, 14);
                    g2.drawLine(x + 8, y + 4, x + 8, y + 12);
                    g2.drawLine(x + 4, y + 8, x + 12, y + 8);
                    break;
                case 3: // Suppliers building
                    g2.drawRect(x + 2, y + 2, 12, 13);
                    g2.drawLine(x + 5, y + 5, x + 6, y + 5);
                    g2.drawLine(x + 10, y + 5, x + 11, y + 5);
                    g2.drawLine(x + 5, y + 9, x + 6, y + 9);
                    g2.drawLine(x + 10, y + 9, x + 11, y + 9);
                    g2.drawRect(x + 6, y + 12, 4, 3);
                    break;
                case 4: // Stock Transactions arrows
                    g2.drawLine(x + 2, y + 5, x + 14, y + 5);
                    g2.drawLine(x + 11, y + 2, x + 14, y + 5);
                    g2.drawLine(x + 11, y + 8, x + 14, y + 5);
                    g2.drawLine(x + 2, y + 11, x + 14, y + 11);
                    g2.drawLine(x + 2, y + 11, x + 5, y + 8);
                    g2.drawLine(x + 2, y + 11, x + 5, y + 14);
                    break;
                case 5: // Expiry clock/alert
                    g2.drawOval(x + 1, y + 1, 14, 14);
                    g2.drawLine(x + 8, y + 4, x + 8, y + 8);
                    g2.drawLine(x + 8, y + 8, x + 11, y + 10);
                    break;
                case 6: // Reports chart
                    g2.drawLine(x + 2, y + 14, x + 14, y + 14);
                    g2.drawRect(x + 3, y + 8, 2, 6);
                    g2.drawRect(x + 7, y + 4, 2, 10);
                    g2.drawRect(x + 11, y + 6, 2, 8);
                    break;
                default: // Exit door
                    g2.drawLine(x + 2, y + 2, x + 9, y + 2);
                    g2.drawLine(x + 2, y + 2, x + 2, y + 14);
                    g2.drawLine(x + 2, y + 14, x + 9, y + 14);
                    g2.drawLine(x + 7, y + 8, x + 14, y + 8);
                    g2.drawLine(x + 11, y + 5, x + 14, y + 8);
                    g2.drawLine(x + 11, y + 11, x + 14, y + 8);
                    break;
            }
        }
    }
}
