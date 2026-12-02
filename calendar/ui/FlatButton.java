package calendar.ui;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

/**
 * 自绘扁平按钮：不依赖系统外观，避免深色界面出现白底/缺字方块。
 */
public class FlatButton extends JButton {
    public enum Glyph { NONE, PLAY, PAUSE, STOP, PLUS, MINUS, CHEVRON_DOWN, CHEVRON_UP, TRIANGLE_UP, TRIANGLE_DOWN, CHECK }
    public enum Style { DARK, GHOST, ACCENT }

    private Glyph glyph = Glyph.NONE;
    private Style style = Style.DARK;
    private int radius = 7;
    private int horizontalPadding = 13;
    private boolean bordered = true;
    private boolean explicitSize;
    private Color textColor;

    public FlatButton(String text) {
        this(text, Glyph.NONE);
    }

    public FlatButton(String text, Glyph glyph) {
        super(text);
        this.glyph = glyph;
        setFont(Theme.font(Font.PLAIN, 13));
        setForeground(Theme.TEXT);
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setMargin(new java.awt.Insets(0, 0, 0, 0));
    }

    public void setGlyph(Glyph glyph) {
        this.glyph = glyph;
        repaint();
    }

    public void setStyle(Style style) {
        this.style = style;
        this.bordered = style != Style.GHOST;
        repaint();
    }

    public void setRadius(int radius) {
        this.radius = radius;
        repaint();
    }

    public void setHorizontalPadding(int horizontalPadding) {
        this.horizontalPadding = horizontalPadding;
        revalidate();
        repaint();
    }

    public void setBordered(boolean bordered) {
        this.bordered = bordered;
        repaint();
    }

    public void setTextColor(Color textColor) {
        this.textColor = textColor;
        repaint();
    }

    @Override
    public void setPreferredSize(Dimension preferredSize) {
        explicitSize = preferredSize != null;
        super.setPreferredSize(preferredSize);
    }

    @Override
    public Dimension getPreferredSize() {
        if (explicitSize) {
            return super.getPreferredSize();
        }
        FontMetrics fm = getFontMetrics(getFont());
        String text = getText();
        int textWidth = text == null ? 0 : fm.stringWidth(text);
        int iconWidth = glyph == Glyph.NONE ? 0 : glyphWidth();
        int gap = (textWidth > 0 && iconWidth > 0) ? 7 : 0;
        int width = textWidth + iconWidth + gap + horizontalPadding * 2;
        int height = Math.max(32, fm.getHeight() + 12);
        return new Dimension(width, height);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        boolean pressed = getModel().isPressed();
        boolean hover = getModel().isRollover();
        boolean enabled = isEnabled();

        Color fill;
        Color text;
        Color border;
        switch (style) {
            case GHOST:
                fill = pressed ? Theme.CONTROL_PRESSED : hover ? Theme.CONTROL : null;
                text = enabled ? Theme.MUTED : Theme.DISABLED;
                border = null;
                break;
            case ACCENT:
                fill = pressed ? Theme.ACCENT_PRESSED : hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
                text = Theme.ON_ACCENT;
                border = null;
                break;
            case DARK:
            default:
                fill = pressed ? Theme.CONTROL_PRESSED : hover ? Theme.CONTROL_HOVER : Theme.CONTROL;
                text = enabled ? Theme.TEXT : Theme.DISABLED;
                border = Theme.LINE;
                break;
        }
        if (!enabled) {
            fill = fill == null ? null : Theme.alpha(fill, 110);
        }
        if (enabled && textColor != null) {
            text = textColor;
        }

        if (fill != null) {
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, w, h, radius, radius);
        }
        if (bordered && border != null) {
            g2.setColor(isFocusOwner() ? Theme.ACCENT : border);
            g2.drawRoundRect(0, 0, w - 1, h - 1, radius, radius);
        }

        FontMetrics fm = g2.getFontMetrics(getFont());
        String label = getText() == null ? "" : getText();
        int iconWidth = glyph == Glyph.NONE ? 0 : glyphWidth();
        int textWidth = fm.stringWidth(label);
        int gap = (textWidth > 0 && iconWidth > 0) ? 7 : 0;
        int totalWidth = iconWidth + gap + textWidth;
        int x = (w - totalWidth) / 2;
        int centerY = h / 2;

        g2.setColor(text);
        if (iconWidth > 0) {
            drawGlyph(g2, x, centerY);
        }
        if (textWidth > 0) {
            int baseline = centerY + (fm.getAscent() - fm.getDescent()) / 2;
            g2.setFont(getFont());
            g2.drawString(label, x + iconWidth + gap, baseline);
        }
        g2.dispose();
    }

    private int glyphWidth() {
        switch (glyph) {
            case PLAY:
                return 11;
            case PAUSE:
                return 9;
            case STOP:
                return 9;
            case PLUS:
            case MINUS:
                return 11;
            case CHEVRON_DOWN:
            case CHEVRON_UP:
                return 10;
            case TRIANGLE_UP:
            case TRIANGLE_DOWN:
                return 9;
            case CHECK:
                return 12;
            default:
                return 0;
        }
    }

    private void drawGlyph(Graphics2D g2, int x, int cy) {
        int gx = x + glyphWidth() / 2;
        switch (glyph) {
            case PLAY: {
                Path2D p = new Path2D.Double();
                p.moveTo(gx - 4, cy - 6);
                p.lineTo(gx + 6, cy);
                p.lineTo(gx - 4, cy + 6);
                p.closePath();
                g2.fill(p);
                break;
            }
            case PAUSE: {
                g2.fillRoundRect(gx - 5, cy - 6, 3, 12, 1, 1);
                g2.fillRoundRect(gx + 1, cy - 6, 3, 12, 1, 1);
                break;
            }
            case STOP:
                g2.fillRoundRect(gx - 4, cy - 4, 9, 9, 2, 2);
                break;
            case PLUS:
                g2.fillRoundRect(gx - 5, cy - 1, 11, 2, 1, 1);
                g2.fillRoundRect(gx - 1, cy - 5, 2, 11, 1, 1);
                break;
            case MINUS:
                g2.fillRoundRect(gx - 5, cy - 1, 11, 2, 1, 1);
                break;
            case CHEVRON_DOWN:
            case CHEVRON_UP: {
                Path2D p = new Path2D.Double();
                int dy = glyph == Glyph.CHEVRON_DOWN ? 3 : -3;
                p.moveTo(gx - 5, cy - dy);
                p.lineTo(gx, cy + dy);
                p.lineTo(gx + 5, cy - dy);
                g2.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND,
                        java.awt.BasicStroke.JOIN_ROUND));
                g2.draw(p);
                break;
            }
            case TRIANGLE_UP:
            case TRIANGLE_DOWN: {
                Path2D p = new Path2D.Double();
                if (glyph == Glyph.TRIANGLE_UP) {
                    p.moveTo(gx - 4, cy + 3);
                    p.lineTo(gx, cy - 3);
                    p.lineTo(gx + 4, cy + 3);
                } else {
                    p.moveTo(gx - 4, cy - 3);
                    p.lineTo(gx, cy + 3);
                    p.lineTo(gx + 4, cy - 3);
                }
                p.closePath();
                g2.fill(p);
                break;
            }
            case CHECK: {
                Path2D p = new Path2D.Double();
                p.moveTo(gx - 5, cy);
                p.lineTo(gx - 1, cy + 4);
                p.lineTo(gx + 6, cy - 5);
                g2.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND,
                        java.awt.BasicStroke.JOIN_ROUND));
                g2.draw(p);
                break;
            }
            default:
                break;
        }
    }
}
