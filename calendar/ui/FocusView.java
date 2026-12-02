package calendar.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 右侧沉浸式专注界面：进度环 + 倒计时 + 暂停/结束。
 */
public class FocusView extends JPanel {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final FocusSession session;
    private final Ring ring;
    private final JLabel infoLabel = Theme.label("", Font.PLAIN, 12, Theme.MUTED);
    private final FlatButton pauseButton = new FlatButton("暂停", FlatButton.Glyph.PAUSE);
    private final FlatButton endButton = new FlatButton("结束专注");

    public FocusView(FocusSession session, Runnable onBack) {
        this.session = session;
        this.ring = new Ring(session);
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = Theme.label("专注模式", Font.BOLD, 15, Theme.TEXT);
        top.add(title, BorderLayout.WEST);
        FlatButton back = new FlatButton("返回日程");
        back.setStyle(FlatButton.Style.GHOST);
        back.setPreferredSize(new Dimension(88, 32));
        back.addActionListener(e -> {
            if (onBack != null) {
                onBack.run();
            }
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(back);
        top.add(backWrap, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        ring.setAlignmentX(CENTER_ALIGNMENT);
        infoLabel.setAlignmentX(CENTER_ALIGNMENT);
        infoLabel.setHorizontalAlignment(SwingConstants.CENTER);

        center.add(Box.createVerticalGlue());
        center.add(ring);
        center.add(Box.createVerticalStrut(14));
        center.add(infoLabel);
        center.add(Box.createVerticalStrut(22));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        actions.setOpaque(false);
        pauseButton.setStyle(FlatButton.Style.DARK);
        pauseButton.setPreferredSize(new Dimension(112, 40));
        pauseButton.setFont(Theme.font(Font.BOLD, 13));
        endButton.setStyle(FlatButton.Style.GHOST);
        endButton.setPreferredSize(new Dimension(104, 40));
        actions.add(pauseButton);
        actions.add(endButton);
        actions.setAlignmentX(CENTER_ALIGNMENT);
        center.add(actions);
        center.add(Box.createVerticalStrut(16));

        JLabel hint = Theme.label("专注期间提醒仍会照常弹出", Font.PLAIN, 11, Theme.DIM);
        hint.setAlignmentX(CENTER_ALIGNMENT);
        center.add(hint);
        center.add(Box.createVerticalGlue());
        add(center, BorderLayout.CENTER);

        pauseButton.addActionListener(e -> {
            if (session.getState() == FocusSession.State.RUNNING) {
                session.pause();
            } else if (session.getState() == FocusSession.State.PAUSED) {
                session.resume();
            }
        });
        endButton.addActionListener(e -> {
            boolean confirmed = Dialogs.confirm(this, "结束专注",
                    "结束本次专注？剩余时间将不会保留。", "结束");
            if (confirmed) {
                session.stop();
            }
        });

        refresh();
    }

    public void refresh() {
        FocusSession.State state = session.getState();
        ring.repaint();

        if (state == FocusSession.State.RUNNING) {
            pauseButton.setText("暂停");
            pauseButton.setGlyph(FlatButton.Glyph.PAUSE);
        } else if (state == FocusSession.State.PAUSED) {
            pauseButton.setText("继续");
            pauseButton.setGlyph(FlatButton.Glyph.PLAY);
        }

        boolean completed = state == FocusSession.State.COMPLETED;
        pauseButton.setVisible(!completed);
        endButton.setVisible(!completed);

        LocalDateTime start = session.getStartDateTime();
        LocalDateTime end = session.getProjectedEndDateTime();
        if (start != null && end != null) {
            String text = "共 " + session.getMinutes() + " 分钟 · "
                    + start.format(TIME) + " – " + end.format(TIME);
            if (state == FocusSession.State.PAUSED) {
                text += " · 已暂停";
            }
            infoLabel.setText(text);
        } else {
            infoLabel.setText("共 " + session.getMinutes() + " 分钟");
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Theme.CARD);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        g2.setColor(Theme.LINE);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        g2.dispose();
        super.paintComponent(g);
    }

    private static class Ring extends JComponent {
        private final FocusSession session;

        Ring(FocusSession session) {
            this.session = session;
            setPreferredSize(new Dimension(320, 320));
            setMinimumSize(new Dimension(320, 320));
            setMaximumSize(new Dimension(320, 320));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight());
            int inset = 16;
            int diameter = size - inset * 2;
            int x = (getWidth() - diameter) / 2;
            int y = (getHeight() - diameter) / 2;

            g2.setStroke(new java.awt.BasicStroke(11f, java.awt.BasicStroke.CAP_ROUND,
                    java.awt.BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(0x37, 0x37, 0x37));
            g2.draw(new Arc2D.Double(x, y, diameter, diameter, 90, -360, Arc2D.OPEN));

            double progress = session.getProgress();
            if (progress > 0) {
                g2.setColor(session.getState() == FocusSession.State.PAUSED
                        ? Theme.alpha(Theme.ACCENT, 150) : Theme.ACCENT);
                g2.draw(new Arc2D.Double(x, y, diameter, diameter, 90, -360 * progress, Arc2D.OPEN));
            }

            int centerX = getWidth() / 2;
            int centerY = getHeight() / 2;
            if (session.getState() == FocusSession.State.COMPLETED) {
                g2.setFont(Theme.font(Font.BOLD, 42));
                String text = "完成";
                FontMetricsHolder metrics = metrics(g2, text);
                g2.setColor(Theme.TEXT);
                g2.drawString(text, centerX - metrics.width / 2, centerY + 4);
                g2.setFont(Theme.font(Font.PLAIN, 13));
                String sub = "本次专注 " + session.getMinutes() + " 分钟";
                FontMetricsHolder subMetrics = metrics(g2, sub);
                g2.setColor(Theme.MUTED);
                g2.drawString(sub, centerX - subMetrics.width / 2, centerY + 34);
            } else {
                int seconds = session.getRemainingSeconds();
                String text = String.format("%02d:%02d", seconds / 60, seconds % 60);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 54));
                FontMetricsHolder metrics = metrics(g2, text);
                g2.setColor(Theme.TEXT);
                g2.drawString(text, centerX - metrics.width / 2, centerY + 8);

                g2.setFont(Theme.font(Font.PLAIN, 12));
                String sub = session.getState() == FocusSession.State.PAUSED ? "已暂停" : "剩余时间";
                FontMetricsHolder subMetrics = metrics(g2, sub);
                g2.setColor(session.getState() == FocusSession.State.PAUSED ? Theme.MUTED : Theme.DIM);
                g2.drawString(sub, centerX - subMetrics.width / 2, centerY + 36);
            }
            g2.dispose();
        }

        private FontMetricsHolder metrics(Graphics2D g2, String text) {
            java.awt.FontMetrics fm = g2.getFontMetrics();
            return new FontMetricsHolder(fm.stringWidth(text), fm.getAscent());
        }
    }

    private static class FontMetricsHolder {
        final int width;
        final int ascent;

        FontMetricsHolder(int width, int ascent) {
            this.width = width;
            this.ascent = ascent;
        }
    }
}
