package gui;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * Shared design system, color palette, typography, and custom animated Swing components
 * for the MediStock medical inventory dashboard.
 */
public final class Theme {
    // Medical White & Soft Blue/Teal Palette
    public static final Color BG_APP = new Color(243, 248, 252);
    public static final Color BG_CARD = Color.WHITE;
    public static final Color BG_SUBTLE = new Color(248, 251, 254);
    public static final Color BG_SIDEBAR = new Color(13, 38, 63);
    public static final Color BG_SIDEBAR_DARK = new Color(9, 27, 46);
    public static final Color BG_SIDEBAR_HOVER = new Color(24, 58, 92);

    public static final Color PRIMARY_TEAL = new Color(13, 148, 136);
    public static final Color PRIMARY_TEAL_DARK = new Color(15, 118, 110);
    public static final Color PRIMARY_TEAL_BRIGHT = new Color(20, 184, 166);
    public static final Color PRIMARY_TEAL_SOFT = new Color(204, 251, 241);

    public static final Color ACCENT_BLUE = new Color(2, 132, 199);
    public static final Color ACCENT_BLUE_DARK = new Color(3, 105, 161);
    public static final Color ACCENT_BLUE_SOFT = new Color(224, 242, 254);

    public static final Color TEXT_PRIMARY = new Color(15, 23, 42);
    public static final Color TEXT_SECONDARY = new Color(100, 116, 139);
    public static final Color TEXT_MUTED = new Color(148, 163, 184);

    public static final Color BORDER_SUBTLE = new Color(219, 231, 243);
    public static final Color TABLE_HEADER_BG = new Color(235, 243, 250);
    public static final Color TABLE_STRIPE = new Color(249, 252, 255);
    public static final Color TABLE_SELECTION = new Color(219, 244, 241);

    public static final Color DANGER_RED = new Color(220, 38, 38);
    public static final Color DANGER_RED_SOFT = new Color(254, 226, 226);
    public static final Color WARNING_ORANGE = new Color(234, 88, 12);
    public static final Color WARNING_ORANGE_SOFT = new Color(255, 237, 213);
    public static final Color SUCCESS_GREEN = new Color(22, 163, 74);
    public static final Color SUCCESS_GREEN_SOFT = new Color(220, 252, 231);

    // Typography
    public static final Font FONT_BRAND = new Font("Segoe UI", Font.BOLD, 20);
    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FONT_KPI = new Font("Segoe UI", Font.BOLD, 28);

    private Theme() {
    }

    /**
     * Cubic ease-out curve for smooth 60fps UI animations.
     */
    public static double easeOutCubic(double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        double inv = 1.0 - clamped;
        return 1.0 - (inv * inv * inv);
    }

    /**
     * Linearly blends two colors by ratio t in [0, 1].
     */
    public static Color interpolateColor(Color a, Color b, double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        int r = (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * c);
        int g = (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * c);
        int bl = (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * c);
        int al = (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * c);
        return new Color(r, g, bl, al);
    }

    /**
     * Applies consistent modern styling to a JTable and its scroll pane.
     */
    public static void styleTable(JTable table, JScrollPane scrollPane) {
        table.setFont(FONT_BODY);
        table.setForeground(TEXT_PRIMARY);
        table.setBackground(Color.WHITE);
        table.setRowHeight(36);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(235, 241, 247));
        table.setIntercellSpacing(new Dimension(12, 1));
        table.setSelectionBackground(TABLE_SELECTION);
        table.setSelectionForeground(TEXT_PRIMARY);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BODY_BOLD);
        header.setBackground(TABLE_HEADER_BG);
        header.setForeground(TEXT_PRIMARY);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 40));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SUBTLE));

        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                lbl.setBackground(TABLE_HEADER_BG);
                lbl.setForeground(TEXT_PRIMARY);
                lbl.setFont(FONT_BODY_BOLD);
                lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
                return lbl;
            }
        };
        header.setDefaultRenderer(headerRenderer);

        if (scrollPane != null) {
            scrollPane.getViewport().setBackground(Color.WHITE);
            scrollPane.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        }
    }

    /**
     * Styles a JTextField with rounded border and teal focus highlight.
     */
    public static JTextField createTextField(int columns) {
        JTextField field = new JTextField(columns) {
            private boolean focused = false;

            {
                addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent e) {
                        focused = true;
                        repaint();
                    }

                    @Override
                    public void focusLost(FocusEvent e) {
                        focused = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isEditable() && isEnabled() ? Color.WHITE : BG_SUBTLE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }

            @Override
            protected void paintBorder(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(focused ? PRIMARY_TEAL : BORDER_SUBTLE);
                g2.setStroke(new BasicStroke(focused ? 1.8f : 1.1f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
                g2.dispose();
            }
        };
        field.setOpaque(false);
        field.setFont(FONT_BODY);
        field.setForeground(TEXT_PRIMARY);
        field.setBorder(new EmptyBorder(8, 12, 8, 12));
        field.setPreferredSize(new Dimension(220, 38));
        return field;
    }

    /**
     * Styles a JComboBox with clean padding and consistent typography.
     */
    public static <T> JComboBox<T> createComboBox(JComboBox<T> combo) {
        combo.setFont(FONT_BODY);
        combo.setBackground(Color.WHITE);
        combo.setForeground(TEXT_PRIMARY);
        combo.setPreferredSize(new Dimension(220, 38));
        combo.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(new EmptyBorder(6, 10, 6, 10));
                lbl.setFont(FONT_BODY);
                if (isSelected) {
                    lbl.setBackground(PRIMARY_TEAL_SOFT);
                    lbl.setForeground(PRIMARY_TEAL_DARK);
                }
                return lbl;
            }
        });
        return combo;
    }

    public static JLabel createFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FONT_BODY_BOLD);
        label.setForeground(TEXT_PRIMARY);
        return label;
    }

    /**
     * Draws a crisp anti-aliased medical cross badge inside a circle or rounded square.
     */
    public static void drawMedicalLogo(Graphics2D g2, int x, int y, int size) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        GradientPaint gp = new GradientPaint(x, y, PRIMARY_TEAL_BRIGHT, x + size, y + size, ACCENT_BLUE);
        g2.setPaint(gp);
        g2.fillRoundRect(x, y, size, size, size / 3, size / 3);

        g2.setColor(Color.WHITE);
        int armThickness = Math.max(4, size / 5);
        int armLength = (int) (size * 0.56);
        int cx = x + size / 2;
        int cy = y + size / 2;
        g2.fillRoundRect(cx - armThickness / 2, cy - armLength / 2, armThickness, armLength, 3, 3);
        g2.fillRoundRect(cx - armLength / 2, cy - armThickness / 2, armLength, armThickness, 3, 3);
    }

    /**
     * Displays an animated sliding toast notification in the top-right corner of the parent window.
     */
    public static void showToast(Component anchor, String message, Color accentColor) {
        if (anchor == null) return;
        Window win = SwingUtilities.getWindowAncestor(anchor);
        if (!(win instanceof javax.swing.RootPaneContainer)) return;

        JRootPane rootPane = ((javax.swing.RootPaneContainer) win).getRootPane();
        JLayeredPane layeredPane = rootPane.getLayeredPane();

        JPanel toast = new JPanel(new BorderLayout(10, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(15, 23, 42, 238));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.setColor(accentColor);
                g2.fillRoundRect(0, 0, 6, getHeight(), 6, 6);
                g2.dispose();
            }
        };
        toast.setOpaque(false);
        toast.setBorder(new EmptyBorder(12, 18, 12, 18));

        JLabel textLbl = new JLabel(message);
        textLbl.setFont(FONT_BODY_BOLD);
        textLbl.setForeground(Color.WHITE);
        toast.add(textLbl, BorderLayout.CENTER);

        Dimension pref = toast.getPreferredSize();
        int width = Math.min(440, Math.max(240, pref.width + 16));
        int height = Math.max(46, pref.height);
        int targetX = Math.max(16, layeredPane.getWidth() - width - 24);
        int startX = layeredPane.getWidth() + 20;
        int yPos = 22;

        toast.setBounds(startX, yPos, width, height);
        layeredPane.add(toast, JLayeredPane.POPUP_LAYER);

        final int[] step = {0};
        final int slideInSteps = 14;
        Timer inTimer = new Timer(16, null);
        inTimer.addActionListener(e -> {
            step[0]++;
            double progress = easeOutCubic((double) step[0] / slideInSteps);
            int curX = (int) Math.round(startX + (targetX - startX) * progress);
            toast.setLocation(curX, yPos);
            if (step[0] >= slideInSteps) {
                inTimer.stop();
                Timer holdTimer = new Timer(2400, ev -> {
                    final int[] outStep = {0};
                    Timer outTimer = new Timer(16, ev2 -> {
                        outStep[0]++;
                        double p = easeOutCubic((double) outStep[0] / 14.0);
                        int x = (int) Math.round(targetX + (startX - targetX) * p);
                        toast.setLocation(x, yPos);
                        if (outStep[0] >= 14) {
                            ((Timer) ev2.getSource()).stop();
                            layeredPane.remove(toast);
                            layeredPane.repaint();
                        }
                    });
                    outTimer.start();
                });
                holdTimer.setRepeats(false);
                holdTimer.start();
            }
        });
        inTimer.start();
    }

    /**
     * Rounded card container with subtle border and optional soft shadow.
     */
    public static class RoundedPanel extends JPanel {
        private int radius;
        private Color fillColor;
        private Color borderColor;
        private boolean drawShadow;

        public RoundedPanel(int radius, Color fillColor) {
            this(radius, fillColor, BORDER_SUBTLE, true);
        }

        public RoundedPanel(int radius, Color fillColor, Color borderColor, boolean drawShadow) {
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            this.drawShadow = drawShadow;
            setOpaque(false);
        }

        public void setFillColor(Color fillColor) {
            this.fillColor = fillColor;
            repaint();
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int pad = drawShadow ? 3 : 1;

            if (drawShadow) {
                g2.setColor(new Color(15, 23, 42, 14));
                g2.fillRoundRect(2, 4, w - 4, h - 4, radius, radius);
            }

            g2.setColor(fillColor);
            g2.fillRoundRect(0, 0, w - pad, h - pad, radius, radius);

            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, w - pad - 1, h - pad - 1, radius, radius);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Rounded button with smooth 60fps hover and press color transitions.
     */
    public static class AnimatedButton extends JButton {
        private Color baseColor;
        private Color hoverColor;
        private Color textColor;
        private double hoverProgress = 0.0;
        private boolean hovered = false;
        private boolean pressed = false;
        private final Timer animTimer;
        private int radius = 12;

        public AnimatedButton(String text, Color baseColor, Color hoverColor, Color textColor) {
            super(text);
            this.baseColor = baseColor;
            this.hoverColor = hoverColor;
            this.textColor = textColor;

            setFont(FONT_BODY_BOLD);
            setForeground(textColor);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(9, 18, 9, 18));

            animTimer = new Timer(16, e -> {
                double target = hovered ? 1.0 : 0.0;
                double step = 0.16;
                if (Math.abs(hoverProgress - target) <= step) {
                    hoverProgress = target;
                    ((Timer) e.getSource()).stop();
                } else {
                    hoverProgress += hovered ? step : -step;
                }
                repaint();
            });

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    if (!animTimer.isRunning()) animTimer.start();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    pressed = false;
                    if (!animTimer.isRunning()) animTimer.start();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressed = true;
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressed = false;
                    repaint();
                }
            });
        }

        public static AnimatedButton primary(String text) {
            return new AnimatedButton(text, PRIMARY_TEAL, PRIMARY_TEAL_DARK, Color.WHITE);
        }

        public static AnimatedButton secondary(String text) {
            return new AnimatedButton(text, ACCENT_BLUE, ACCENT_BLUE_DARK, Color.WHITE);
        }

        public static AnimatedButton danger(String text) {
            return new AnimatedButton(text, DANGER_RED, new Color(185, 28, 28), Color.WHITE);
        }

        public static AnimatedButton subtle(String text) {
            return new AnimatedButton(text, new Color(235, 242, 249), new Color(219, 231, 243), TEXT_PRIMARY);
        }

        public void setColors(Color base, Color hover, Color fg) {
            this.baseColor = base;
            this.hoverColor = hover;
            this.textColor = fg;
            setForeground(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Color fill = interpolateColor(baseColor, hoverColor, hoverProgress);
            if (!isEnabled()) {
                fill = new Color(203, 213, 225);
            } else if (pressed) {
                fill = fill.darker();
            }

            int yOffset = pressed ? 1 : 0;
            g2.setColor(fill);
            g2.fillRoundRect(0, yOffset, getWidth(), getHeight() - 1, radius, radius);

            g2.setColor(isEnabled() ? textColor : TEXT_SECONDARY);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int tx = (getWidth() - fm.stringWidth(getText())) / 2;
            int ty = ((getHeight() - fm.getHeight()) / 2) + fm.getAscent() + yOffset;
            g2.drawString(getText(), tx, ty);
            g2.dispose();
        }
    }

    /**
     * Animated KPI stat card that smoothly counts up to its numeric target and lifts on hover.
     */
    public static class AnimatedStatCard extends RoundedPanel {
        private final JLabel titleLabel;
        private final JLabel valueLabel;
        private final JLabel subtitleLabel;
        private Color accentColor;
        private int currentDisplayedValue = 0;
        private int targetValue = 0;
        private boolean hovered = false;
        private Timer countTimer;
        private Consumer<Void> onClick;

        public AnimatedStatCard(String title, String subtitle, Color accentColor) {
            super(16, Color.WHITE, BORDER_SUBTLE, true);
            this.accentColor = accentColor;
            setLayout(new BorderLayout(0, 6));
            setBorder(new EmptyBorder(16, 18, 16, 18));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JPanel topRow = new JPanel(new BorderLayout());
            topRow.setOpaque(false);

            titleLabel = new JLabel(title);
            titleLabel.setFont(FONT_BODY_BOLD);
            titleLabel.setForeground(TEXT_SECONDARY);
            topRow.add(titleLabel, BorderLayout.WEST);

            JPanel dot = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(), 35));
                    g2.fillOval(0, 0, 24, 24);
                    g2.setColor(accentColor);
                    g2.fillOval(7, 7, 10, 10);
                    g2.dispose();
                }
            };
            dot.setPreferredSize(new Dimension(24, 24));
            dot.setOpaque(false);
            topRow.add(dot, BorderLayout.EAST);

            valueLabel = new JLabel("0");
            valueLabel.setFont(FONT_KPI);
            valueLabel.setForeground(TEXT_PRIMARY);

            subtitleLabel = new JLabel(subtitle);
            subtitleLabel.setFont(FONT_SMALL);
            subtitleLabel.setForeground(TEXT_MUTED);

            add(topRow, BorderLayout.NORTH);
            add(valueLabel, BorderLayout.CENTER);
            add(subtitleLabel, BorderLayout.SOUTH);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    setBorderColor(accentColor);
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    setBorderColor(BORDER_SUBTLE);
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (onClick != null) onClick.accept(null);
                }
            });
        }

        public void setOnClick(Runnable action) {
            this.onClick = action != null ? v -> action.run() : null;
        }

        public void animateToValue(int newValue, String updatedSubtitle) {
            if (updatedSubtitle != null) {
                subtitleLabel.setText(updatedSubtitle);
            }
            if (countTimer != null && countTimer.isRunning()) {
                countTimer.stop();
            }
            final int startVal = currentDisplayedValue;
            this.targetValue = newValue;
            if (startVal == targetValue) {
                valueLabel.setText(String.format("%,d", targetValue));
                return;
            }

            final int[] frame = {0};
            final int totalFrames = 26;
            countTimer = new Timer(16, e -> {
                frame[0]++;
                double p = easeOutCubic((double) frame[0] / totalFrames);
                currentDisplayedValue = (int) Math.round(startVal + (targetValue - startVal) * p);
                valueLabel.setText(String.format("%,d", currentDisplayedValue));
                if (frame[0] >= totalFrames) {
                    currentDisplayedValue = targetValue;
                    valueLabel.setText(String.format("%,d", targetValue));
                    ((Timer) e.getSource()).stop();
                }
            });
            countTimer.start();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (hovered) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate(0, -2);
                super.paintComponent(g2);
                g2.dispose();
            } else {
                super.paintComponent(g);
            }
            // Left vertical accent pill
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(accentColor);
            g2.fillRoundRect(0, 14, 4, Math.max(12, getHeight() - 32), 4, 4);
            g2.dispose();
        }
    }

    /**
     * Container panel that performs a smooth horizontal slide + alpha cross-fade transition
     * whenever switching between navigation views.
     */
    public static class SlideTransitionPanel extends JPanel {
        private JComponent currentComponent;
        private BufferedImage outgoingSnapshot;
        private BufferedImage incomingSnapshot;
        private Timer transitionTimer;
        private double animProgress = 1.0;
        private boolean animating = false;

        public SlideTransitionPanel() {
            setLayout(new BorderLayout());
            setBackground(BG_APP);
            setOpaque(true);
        }

        public void showImmediate(JComponent next) {
            if (transitionTimer != null && transitionTimer.isRunning()) {
                transitionTimer.stop();
            }
            animating = false;
            removeAll();
            currentComponent = next;
            add(next, BorderLayout.CENTER);
            revalidate();
            repaint();
        }

        public void slideTo(JComponent next) {
            if (next == currentComponent) return;
            if (currentComponent == null || getWidth() <= 0 || getHeight() <= 0) {
                showImmediate(next);
                return;
            }

            if (transitionTimer != null && transitionTimer.isRunning()) {
                transitionTimer.stop();
            }

            int w = getWidth();
            int h = getHeight();

            // Snapshot outgoing view
            outgoingSnapshot = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D og = outgoingSnapshot.createGraphics();
            currentComponent.paint(og);
            og.dispose();

            // Swap component, layout it invisibly, and snapshot incoming view
            removeAll();
            currentComponent = next;
            add(next, BorderLayout.CENTER);
            next.setBounds(0, 0, w, h);
            next.doLayout();
            validate();

            incomingSnapshot = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = incomingSnapshot.createGraphics();
            next.paint(ig);
            ig.dispose();

            next.setVisible(false);
            animating = true;
            animProgress = 0.0;

            final int[] frame = {0};
            final int totalFrames = 16; // ~256ms crisp 60fps slide
            transitionTimer = new Timer(16, e -> {
                frame[0]++;
                animProgress = easeOutCubic((double) frame[0] / totalFrames);
                repaint();
                if (frame[0] >= totalFrames) {
                    ((Timer) e.getSource()).stop();
                    animating = false;
                    outgoingSnapshot = null;
                    incomingSnapshot = null;
                    if (currentComponent != null) {
                        currentComponent.setVisible(true);
                    }
                    revalidate();
                    repaint();
                }
            });
            transitionTimer.start();
        }

        @Override
        protected void paintChildren(Graphics g) {
            if (!animating) {
                super.paintChildren(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(BG_APP);
            g2.fillRect(0, 0, getWidth(), getHeight());

            int slideDistance = 64;
            int outOffset = (int) Math.round(-slideDistance * 0.45 * animProgress);
            int inOffset = (int) Math.round(slideDistance * (1.0 - animProgress));

            if (outgoingSnapshot != null) {
                float outAlpha = (float) Math.max(0.0, 1.0 - animProgress);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, outAlpha));
                g2.drawImage(outgoingSnapshot, outOffset, 0, null);
            }
            if (incomingSnapshot != null) {
                float inAlpha = (float) Math.min(1.0, animProgress);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, inAlpha));
                g2.drawImage(incomingSnapshot, inOffset, 0, null);
            }
            g2.dispose();
        }
    }
}
