package calendar.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

/**
 * 统一深色调色板与基础控件样式（参照 Windows 11 深色日程浮出控件）。
 */
public final class Theme {
    public static final Color WINDOW = new Color(0x1B, 0x1B, 0x1D);
    public static final Color CARD = new Color(0x29, 0x29, 0x29);
    public static final Color CARD_ALT = new Color(0x2A, 0x2A, 0x2A);
    public static final Color FIELD = new Color(0x1F, 0x1F, 0x1F);
    public static final Color CONTROL = new Color(0x36, 0x36, 0x36);
    public static final Color CONTROL_HOVER = new Color(0x41, 0x41, 0x41);
    public static final Color CONTROL_PRESSED = new Color(0x2E, 0x2E, 0x2E);
    public static final Color LINE = new Color(0x3A, 0x3A, 0x3A);
    public static final Color LINE_SOFT = new Color(0x32, 0x32, 0x32);
    public static final Color TEXT = new Color(0xEC, 0xEC, 0xEC);
    public static final Color MUTED = new Color(0xB4, 0xB4, 0xB4);
    public static final Color DIM = new Color(0x7A, 0x7A, 0x7A);
    public static final Color DISABLED = new Color(0x5A, 0x5A, 0x5A);
    public static final Color ACCENT = new Color(0x4C, 0xC2, 0xFF);
    public static final Color ACCENT_HOVER = new Color(0x6B, 0xCB, 0xFF);
    public static final Color ACCENT_PRESSED = new Color(0x39, 0xAC, 0xE6);
    public static final Color ON_ACCENT = new Color(0x10, 0x10, 0x10);
    public static final Color DANGER = new Color(0xFF, 0x6B, 0x6B);
    public static final Color[] EVENT_PALETTE = {
        new Color(0x4C, 0x8D, 0xFF), new Color(0xE0, 0x5A, 0x6B),
        new Color(0x47, 0xB8, 0x81), new Color(0xE8, 0xA3, 0x3D),
        new Color(0xA7, 0x8B, 0xFA), new Color(0xF0, 0x71, 0x67),
        new Color(0x38, 0xBD, 0xF8), new Color(0xC0, 0x84, 0xFC)
    };

    private static final String FONT_FAMILY = "Microsoft YaHei UI";

    private Theme() {
    }

    public static Font font(int style, int size) {
        return new Font(FONT_FAMILY, style, size);
    }

    public static JLabel label(String text, int style, int size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font(style, size));
        label.setForeground(color);
        return label;
    }

    public static JTextField textField(int columns) {
        JTextField field = new JTextField(columns);
        field.setFont(font(Font.PLAIN, 14));
        field.setBackground(FIELD);
        field.setForeground(TEXT);
        field.setCaretColor(ACCENT);
        field.setSelectionColor(new Color(0x2A, 0x5F, 0x7A));
        field.setSelectedTextColor(TEXT);
        field.setBorder(fieldBorder(false));
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                field.setBorder(fieldBorder(true));
            }

            @Override
            public void focusLost(FocusEvent e) {
                field.setBorder(fieldBorder(false));
            }
        });
        return field;
    }

    public static JTextArea textArea(int rows, int columns) {
        JTextArea area = new JTextArea(rows, columns);
        area.setFont(font(Font.PLAIN, 14));
        area.setBackground(FIELD);
        area.setForeground(TEXT);
        area.setCaretColor(ACCENT);
        area.setSelectionColor(new Color(0x2A, 0x5F, 0x7A));
        area.setSelectedTextColor(TEXT);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        return area;
    }

    public static Border fieldBorder(boolean focused) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(focused ? ACCENT : LINE),
                BorderFactory.createEmptyBorder(7, 10, 7, 10));
    }

    public static JScrollPane scroll(Component view, Color background) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setBackground(background);
        styleScrollBar(scroll.getVerticalScrollBar());
        styleScrollBar(scroll.getHorizontalScrollBar());
        return scroll;
    }

    private static void styleScrollBar(JScrollBar bar) {
        bar.setUI(new DarkScrollBarUI());
        bar.setOpaque(false);
        bar.setUnitIncrement(26);
        bar.setPreferredSize(new Dimension(11, 11));
        bar.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
    }

    public static void styleList(JList<?> list, Color background) {
        list.setBackground(background);
        list.setForeground(TEXT);
        list.setSelectionBackground(new Color(0x3A, 0x3A, 0x3A));
        list.setSelectionForeground(TEXT);
        list.setFont(font(Font.PLAIN, 13));
        list.setFixedCellHeight(58);
    }

    public static RoundedPanel card(int radius) {
        return new RoundedPanel(new java.awt.BorderLayout(), CARD, null, radius);
    }

    public static Color parseColor(String value, Color fallback) {
        if (value != null) {
            try {
                if (value.matches("#[0-9a-fA-F]{6}")) {
                    return Color.decode(value);
                }
                if (value.matches("\\d+")) {
                    return new Color(Integer.parseInt(value));
                }
            } catch (Exception ignored) {
                // 使用回退颜色
            }
        }
        return fallback;
    }

    /** 按背景亮度选择黑/白前景色。 */
    public static Color contrast(Color background) {
        double luminance = 0.2126 * background.getRed() / 255.0
                + 0.7152 * background.getGreen() / 255.0
                + 0.0722 * background.getBlue() / 255.0;
        return luminance > 0.55 ? new Color(0x14, 0x14, 0x14) : Color.WHITE;
    }

    public static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    /** 事件颜色：#RRGGBB/十进制优先，其余按标题稳定映射到调色板。 */
    public static Color eventColor(String value, String title) {
        Color parsed = parseColor(value, null);
        if (parsed != null) {
            return parsed;
        }
        int hash = title == null ? 0 : title.hashCode();
        return EVENT_PALETTE[Math.abs(hash) % EVENT_PALETTE.length];
    }

    /** 圆角卡片，自身绘制背景与 1px 边框，子组件需透明。 */
    public static class RoundedPanel extends javax.swing.JPanel {
        private final int radius;
        private Color fill;
        private Color border;

        public RoundedPanel(LayoutManager layout, Color fill, Color border, int radius) {
            super(layout);
            this.fill = fill;
            this.border = border;
            this.radius = radius;
            setOpaque(false);
        }

        public void setFill(Color fill) {
            this.fill = fill;
            repaint();
        }

        public void setBorderColor(Color border) {
            this.border = border;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            if (fill != null) {
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, w, h, radius, radius);
            }
            if (border != null) {
                g2.setColor(border);
                g2.drawRoundRect(0, 0, w - 1, h - 1, radius, radius);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 无箭头按钮、深色圆角滑块滚动条。 */
    public static class DarkScrollBarUI extends BasicScrollBarUI {
        private final Color thumb = new Color(0x4A, 0x4A, 0x4A);

        @Override
        protected void configureScrollBarColors() {
            trackColor = Theme.CARD;
            thumbColor = thumb;
        }

        @Override
        protected javax.swing.JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected javax.swing.JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private javax.swing.JButton zeroButton() {
            javax.swing.JButton button = new javax.swing.JButton();
            Dimension zero = new Dimension(0, 0);
            button.setPreferredSize(zero);
            button.setMinimumSize(zero);
            button.setMaximumSize(zero);
            return button;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
            // 轨道保持卡片底色，不额外绘制
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
            if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(thumb);
            g2.fillRoundRect(thumbBounds.x + 3, thumbBounds.y + 3,
                    Math.max(1, thumbBounds.width - 6), Math.max(1, thumbBounds.height - 6), 6, 6);
            g2.dispose();
        }
    }
}
