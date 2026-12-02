package calendar.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 浮出控件底部的专注栏：− 30 分钟 + 开始专注，运行时显示倒计时与暂停/结束。
 */
public class FocusPanel extends JPanel {
    private final FocusSession session;
    private final Runnable openFocusView;
    private final JLabel valueLabel = new JLabel("", SwingConstants.CENTER);
    private final FlatButton minusButton = new FlatButton("", FlatButton.Glyph.MINUS);
    private final FlatButton plusButton = new FlatButton("", FlatButton.Glyph.PLUS);
    private final FlatButton stopButton = new FlatButton("", FlatButton.Glyph.STOP);
    private final FlatButton primaryButton = new FlatButton("开始专注", FlatButton.Glyph.PLAY);

    public FocusPanel(FocusSession session, Runnable openFocusView) {
        this.session = session;
        this.openFocusView = openFocusView;
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(16, 16, 18, 16));
        setPreferredSize(new Dimension(0, 84));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));

        for (FlatButton button : new FlatButton[]{minusButton, plusButton, stopButton}) {
            button.setStyle(FlatButton.Style.DARK);
            button.setPreferredSize(new Dimension(32, 32));
            button.setRadius(7);
            button.setHorizontalPadding(8);
        }
        stopButton.setGlyph(FlatButton.Glyph.STOP);

        valueLabel.setFont(Theme.font(Font.BOLD, 15));
        valueLabel.setForeground(Theme.TEXT);
        valueLabel.setPreferredSize(new Dimension(82, 32));
        valueLabel.setMaximumSize(new Dimension(82, 32));
        valueLabel.setMinimumSize(new Dimension(82, 32));
        valueLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        valueLabel.setToolTipText("打开专注模式");
        valueLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (session.isActive() && openFocusView != null) {
                    openFocusView.run();
                }
            }
        });

        minusButton.setToolTipText("减少 5 分钟");
        plusButton.setToolTipText("增加 5 分钟");
        stopButton.setToolTipText("结束专注");
        primaryButton.setStyle(FlatButton.Style.DARK);
        primaryButton.setPreferredSize(new Dimension(112, 34));
        primaryButton.setFont(Theme.font(Font.BOLD, 13));

        left.add(minusButton);
        left.add(Box.createHorizontalStrut(8));
        left.add(valueLabel);
        left.add(Box.createHorizontalStrut(8));
        left.add(plusButton);
        left.add(Box.createHorizontalStrut(8));
        left.add(stopButton);
        left.add(Box.createHorizontalGlue());
        add(left, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        right.add(primaryButton);
        add(right, BorderLayout.EAST);

        minusButton.addActionListener(e -> {
            session.setMinutes(session.getMinutes() - FocusSession.STEP_MINUTES);
            refresh();
        });
        plusButton.addActionListener(e -> {
            session.setMinutes(session.getMinutes() + FocusSession.STEP_MINUTES);
            refresh();
        });
        primaryButton.addActionListener(e -> {
            switch (session.getState()) {
                case RUNNING:
                    session.pause();
                    break;
                case PAUSED:
                    session.resume();
                    break;
                case IDLE:
                case COMPLETED:
                default:
                    session.start();
                    break;
            }
        });
        stopButton.addActionListener(e -> {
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
        boolean idle = state == FocusSession.State.IDLE;
        boolean active = state == FocusSession.State.RUNNING || state == FocusSession.State.PAUSED;

        switch (state) {
            case RUNNING:
                valueLabel.setText(format(session.getRemainingSeconds()));
                valueLabel.setFont(Theme.font(Font.BOLD, 16));
                valueLabel.setForeground(Theme.TEXT);
                primaryButton.setText("暂停");
                primaryButton.setGlyph(FlatButton.Glyph.PAUSE);
                primaryButton.setEnabled(true);
                break;
            case PAUSED:
                valueLabel.setText(format(session.getRemainingSeconds()));
                valueLabel.setFont(Theme.font(Font.BOLD, 16));
                valueLabel.setForeground(Theme.MUTED);
                primaryButton.setText("继续");
                primaryButton.setGlyph(FlatButton.Glyph.PLAY);
                primaryButton.setEnabled(true);
                break;
            case COMPLETED:
                valueLabel.setText("00:00");
                valueLabel.setFont(Theme.font(Font.BOLD, 16));
                valueLabel.setForeground(Theme.MUTED);
                primaryButton.setText("已完成");
                primaryButton.setGlyph(FlatButton.Glyph.NONE);
                primaryButton.setEnabled(false);
                break;
            case IDLE:
            default:
                valueLabel.setText(session.getMinutes() + " 分钟");
                valueLabel.setFont(Theme.font(Font.BOLD, 15));
                valueLabel.setForeground(Theme.TEXT);
                primaryButton.setText("开始专注");
                primaryButton.setGlyph(FlatButton.Glyph.PLAY);
                primaryButton.setEnabled(true);
                break;
        }

        minusButton.setEnabled(idle && session.getMinutes() > FocusSession.MIN_MINUTES);
        plusButton.setEnabled(idle && session.getMinutes() < FocusSession.MAX_MINUTES);
        stopButton.setVisible(active);
        valueLabel.setToolTipText(active ? "打开专注模式" : null);
        valueLabel.setCursor(Cursor.getPredefinedCursor(active ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    private static String format(int seconds) {
        int safe = Math.max(0, seconds);
        return String.format("%02d:%02d", safe / 60, safe % 60);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(Theme.LINE);
        g2.drawLine(0, 0, getWidth(), 0);

        if (session.isActive()) {
            int width = getWidth();
            int filled = (int) Math.round(width * session.getProgress());
            g2.setColor(Theme.LINE_SOFT);
            g2.fillRect(0, getHeight() - 3, width, 3);
            g2.setColor(session.getState() == FocusSession.State.PAUSED
                    ? Theme.alpha(Theme.ACCENT, 150) : Theme.ACCENT);
            g2.fillRect(0, getHeight() - 3, Math.max(1, filled), 3);
        }
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.dispose();
    }
}
