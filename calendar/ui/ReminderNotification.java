package calendar.ui;

import calendar.model.Event;
import calendar.model.Reminder;
import calendar.utils.DateTimeUtils;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDateTime;

/**
 * 深色事件提醒通知：非模态、置顶，支持稍后提醒。
 */
public class ReminderNotification extends JDialog {
    private static final int AUTO_CLOSE_SECONDS = 30;
    private final Reminder reminder;
    private Timer autoCloseTimer;
    private Runnable onStateChanged = () -> { };

    public ReminderNotification(Frame parent, Event event, Reminder reminder) {
        super(parent, "事件提醒", false);
        this.reminder = reminder;
        setResizable(false);
        setAlwaysOnTop(true);
        playSound();

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WINDOW);
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(16, 0), Theme.CARD,
                Theme.LINE, 12);
        card.setBorder(BorderFactory.createEmptyBorder(20, 22, 16, 22));

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        JLabel eyebrow = Theme.label("事件提醒", Font.BOLD, 11, Theme.ACCENT);
        eyebrow.setAlignmentX(LEFT_ALIGNMENT);
        content.add(eyebrow);
        content.add(Box.createVerticalStrut(5));

        JLabel title = Theme.label(ellipsize(event.getTitle(), 26), Font.BOLD, 18, Theme.TEXT);
        title.setAlignmentX(LEFT_ALIGNMENT);
        content.add(title);
        content.add(Box.createVerticalStrut(6));

        LocalDateTime start = event.getStartTime();
        String timeText;
        if (event.isAllDay()) {
            timeText = formatDate(start) + " · 全天";
        } else {
            timeText = formatDate(start) + "  " + DateTimeUtils.formatTime(start.toLocalTime())
                    + " – " + DateTimeUtils.formatTime(event.getEndTime().toLocalTime());
        }
        JLabel time = Theme.label(timeText, Font.PLAIN, 12, Theme.MUTED);
        time.setAlignmentX(LEFT_ALIGNMENT);
        content.add(time);

        if (event.getLocation() != null && !event.getLocation().isEmpty()) {
            content.add(Box.createVerticalStrut(4));
            JLabel location = Theme.label("地点 · " + event.getLocation(), Font.PLAIN, 11, Theme.DIM);
            location.setAlignmentX(LEFT_ALIGNMENT);
            content.add(location);
        }

        if (event.getDescription() != null && !event.getDescription().isEmpty()) {
            content.add(Box.createVerticalStrut(10));
            JTextArea description = Theme.textArea(2, 28);
            description.setEditable(false);
            description.setFocusable(false);
            description.setText(event.getDescription());
            description.setBackground(Theme.CARD);
            description.setForeground(Theme.MUTED);
            description.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            description.setAlignmentX(LEFT_ALIGNMENT);
            description.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            description.setPreferredSize(new Dimension(320, 38));
            content.add(description);
        }

        card.add(new BellBadge(), BorderLayout.WEST);
        card.add(content, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        FlatButton snooze = new FlatButton("稍后提醒");
        snooze.setStyle(FlatButton.Style.GHOST);
        snooze.setPreferredSize(new Dimension(96, 34));
        snooze.addActionListener(e -> showSnoozePicker());
        FlatButton dismiss = new FlatButton("关闭");
        dismiss.setStyle(FlatButton.Style.ACCENT);
        dismiss.setPreferredSize(new Dimension(82, 34));
        dismiss.addActionListener(e -> dismiss());
        footer.add(snooze);
        footer.add(dismiss);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(14, 0, 0, 0));
        south.add(footer, BorderLayout.EAST);
        card.add(south, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        setContentPane(root);
        getRootPane().setDefaultButton(dismiss);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dispose();
            }
        });

        pack();
        setMinimumSize(new Dimension(460, 0));
        setLocationRelativeTo(null);
        autoCloseTimer = new Timer(AUTO_CLOSE_SECONDS * 1000, e -> snoozeFor(10));
        autoCloseTimer.setRepeats(false);
        autoCloseTimer.start();
    }

    private void showSnoozePicker() {
        if (autoCloseTimer != null) {
            autoCloseTimer.stop();
        }
        Integer minutes = new SnoozePicker(this).pick();
        if (minutes != null) {
            snoozeFor(minutes);
        } else if (autoCloseTimer != null) {
            autoCloseTimer.start();
        }
    }

    public void setOnStateChanged(Runnable onStateChanged) {
        this.onStateChanged = onStateChanged != null ? onStateChanged : () -> { };
    }

    private void snoozeFor(int minutes) {
        reminder.setSnoozeUntil(LocalDateTime.now().plusMinutes(minutes));
        reminder.setEnabled(true);
        onStateChanged.run();
        dispose();
    }

    private void dismiss() {
        reminder.setDismissed(true);
        onStateChanged.run();
        dispose();
    }

    private static String formatDate(LocalDateTime dateTime) {
        String[] week = {"一", "二", "三", "四", "五", "六", "日"};
        return dateTime.getMonthValue() + "月" + dateTime.getDayOfMonth() + "日 周"
                + week[dateTime.getDayOfWeek().getValue() - 1];
    }

    private static String ellipsize(String text, int max) {
        if (text == null) {
            return "未命名日程";
        }
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    private static void playSound() {
        try {
            java.awt.Toolkit.getDefaultToolkit().beep();
        } catch (Exception ignored) {
            // 无声音设备时忽略
        }
    }

    @Override
    public void dispose() {
        if (autoCloseTimer != null) {
            autoCloseTimer.stop();
            autoCloseTimer = null;
        }
        super.dispose();
    }

    private static class BellBadge extends JPanel {
        BellBadge() {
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
            g2.setStroke(new java.awt.BasicStroke(2.2f, java.awt.BasicStroke.CAP_ROUND,
                    java.awt.BasicStroke.JOIN_ROUND));
            g2.drawOval(17, 17, 22, 22);
            g2.drawLine(28, 22, 28, 29);
            g2.drawLine(28, 29, 33, 32);
            g2.dispose();
        }
    }

    /** 稍后提醒时间选择。 */
    private static class SnoozePicker extends JDialog {
        private static final int[] MINUTES = {5, 10, 15, 30, 60};
        private Integer result;

        SnoozePicker(JDialog owner) {
            super(owner, "稍后提醒", true);
            setResizable(false);
            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(Theme.WINDOW);
            root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(0, 14), Theme.CARD,
                    Theme.LINE, 12);
            card.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

            JLabel label = Theme.label("选择多久后再次提醒", Font.PLAIN, 13, Theme.MUTED);
            card.add(label, BorderLayout.NORTH);

            JPanel options = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            options.setOpaque(false);
            for (int minutes : MINUTES) {
                FlatButton button = new FlatButton(minutes < 60 ? minutes + " 分钟后" : "1 小时后");
                button.setStyle(FlatButton.Style.DARK);
                button.setPreferredSize(new Dimension(82, 34));
                button.addActionListener(e -> {
                    result = minutes;
                    dispose();
                });
                options.add(button);
            }
            card.add(options, BorderLayout.CENTER);

            FlatButton cancel = new FlatButton("取消");
            cancel.setStyle(FlatButton.Style.GHOST);
            cancel.setPreferredSize(new Dimension(72, 32));
            cancel.addActionListener(e -> dispose());
            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            footer.setOpaque(false);
            footer.add(cancel);
            card.add(footer, BorderLayout.SOUTH);

            root.add(card, BorderLayout.CENTER);
            setContentPane(root);
            pack();
            setLocationRelativeTo(owner);
        }

        Integer pick() {
            setVisible(true);
            return result;
        }
    }
}
