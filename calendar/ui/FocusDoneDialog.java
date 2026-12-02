package calendar.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * 专注完成提示（非模态，不阻塞主界面）。
 */
public class FocusDoneDialog extends JDialog {
    private boolean finished;

    public FocusDoneDialog(Component owner, int minutes, boolean whileAway, Runnable onClose) {
        super(owner instanceof java.awt.Frame ? (java.awt.Frame) owner : null, "专注完成", false);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WINDOW);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(), Theme.CARD, Theme.LINE, 12);
        card.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        CheckBadge badge = new CheckBadge();
        badge.setAlignmentX(CENTER_ALIGNMENT);
        content.add(badge);
        content.add(Box.createVerticalStrut(14));

        javax.swing.JLabel title = Theme.label("专注完成", Font.BOLD, 20, Theme.TEXT);
        title.setAlignmentX(CENTER_ALIGNMENT);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        content.add(title);

        content.add(Box.createVerticalStrut(6));
        javax.swing.JLabel subtitle = Theme.label("本次专注 " + minutes + " 分钟", Font.PLAIN, 13, Theme.MUTED);
        subtitle.setAlignmentX(CENTER_ALIGNMENT);
        content.add(subtitle);

        if (whileAway) {
            content.add(Box.createVerticalStrut(4));
            javax.swing.JLabel away = Theme.label("（应用关闭期间已完成）", Font.PLAIN, 11, Theme.DIM);
            away.setAlignmentX(CENTER_ALIGNMENT);
            content.add(away);
        }
        content.add(Box.createVerticalStrut(18));

        FlatButton done = new FlatButton("完成");
        done.setStyle(FlatButton.Style.ACCENT);
        done.setPreferredSize(new Dimension(104, 36));
        done.setAlignmentX(CENTER_ALIGNMENT);
        done.addActionListener(e -> finish(onClose));
        content.add(done);

        card.add(content, BorderLayout.CENTER);
        root.add(card, BorderLayout.CENTER);
        setContentPane(root);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                finish(onClose);
            }
        });
        getRootPane().setDefaultButton(done);

        pack();
        setMinimumSize(new Dimension(360, 270));
        setLocationRelativeTo(owner);
        setAlwaysOnTop(true);
    }

    public void showDialog() {
        setVisible(true);
        toFront();
    }

    private void finish(Runnable onClose) {
        if (finished) {
            return;
        }
        finished = true;
        dispose();
        if (onClose != null) {
            onClose.run();
        }
    }

    private static class CheckBadge extends JPanel {
        CheckBadge() {
            setOpaque(false);
            setPreferredSize(new Dimension(56, 56));
            setMaximumSize(new Dimension(56, 56));
            setMinimumSize(new Dimension(56, 56));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.ACCENT);
            g2.fillOval(0, 0, 56, 56);
            g2.setColor(Theme.ON_ACCENT);
            g2.setStroke(new java.awt.BasicStroke(3.2f, java.awt.BasicStroke.CAP_ROUND,
                    java.awt.BasicStroke.JOIN_ROUND));
            g2.drawLine(16, 29, 24, 37);
            g2.drawLine(24, 37, 40, 20);
            g2.dispose();
        }
    }
}
