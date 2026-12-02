package calendar.ui;

import calendar.utils.LunarUtils;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.ToolTipManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Windows 11 日程浮出控件样式的月历：今日蓝色圆形、农历/节气副标签、事件圆点、键盘式翻月。
 */
public class MonthCalendar extends JPanel {
    public interface Listener {
        void onDateSelected(LocalDate date);

        void onMonthChanged(LocalDate selection);

        void onAddEventRequested(LocalDate date);
    }

    private static final String[] WEEKDAYS = {"一", "二", "三", "四", "五", "六", "日"};
    private static final String[] WEEKDAY_FULL = {"星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"};
    private static final int GRID_PREFERRED_HEIGHT = 384;

    private final JPanel header = new JPanel(new BorderLayout());
    private final JPanel monthSection = new JPanel();
    private final JLabel dateLabel = Theme.label("", Font.BOLD, 19, Theme.TEXT);
    private final JLabel lunarLabel = Theme.label("", Font.PLAIN, 13, Theme.MUTED);
    private final JLabel monthLabel = Theme.label("", Font.BOLD, 15, Theme.TEXT);
    private final FlatButton collapseButton = new FlatButton("", FlatButton.Glyph.CHEVRON_DOWN);
    private final MonthGrid grid = new MonthGrid();

    private Listener listener;
    private LocalDate today = LocalDate.now();
    private LocalDate selection = LocalDate.now();
    private YearMonth displayed = YearMonth.from(selection);
    private Map<LocalDate, List<Color>> eventColors = Collections.emptyMap();
    private boolean collapsed;

    public MonthCalendar() {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(null);

        buildHeader();
        buildMonthSection();
        add(header, BorderLayout.NORTH);
        add(monthSection, BorderLayout.CENTER);

        refreshToday();
        rebuildDays();
        updateMonthLabel();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public LocalDate getSelectedDate() {
        return selection;
    }

    public YearMonth getDisplayedMonth() {
        return displayed;
    }

    public void setEventColors(Map<LocalDate, List<Color>> eventColors) {
        this.eventColors = eventColors == null ? Collections.emptyMap() : eventColors;
        grid.repaint();
    }

    /** 静默设置选中日期；syncMonth 为 true 时同时翻到该日期所在月份。 */
    public void setSelection(LocalDate date, boolean syncMonth) {
        if (date == null) {
            return;
        }
        selection = date;
        if (syncMonth) {
            YearMonth target = YearMonth.from(date);
            if (!target.equals(displayed)) {
                displayed = target;
                rebuildDays();
                updateMonthLabel();
            }
        }
        grid.repaint();
    }

    public void refreshToday() {
        LocalDate now = LocalDate.now();
        boolean changed = !now.equals(today);
        today = now;
        dateLabel.setText(formatDateHeader(now));
        lunarLabel.setText(LunarUtils.getSimplifiedLunarDateString(now));
        if (changed) {
            grid.repaint();
        }
    }

    private void buildHeader() {
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 12));

        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        dateLabel.setAlignmentX(LEFT_ALIGNMENT);
        lunarLabel.setAlignmentX(LEFT_ALIGNMENT);
        texts.add(dateLabel);
        texts.add(Box.createVerticalStrut(3));
        texts.add(lunarLabel);
        header.add(texts, BorderLayout.WEST);

        collapseButton.setStyle(FlatButton.Style.GHOST);
        collapseButton.setPreferredSize(new Dimension(32, 32));
        collapseButton.setRadius(7);
        collapseButton.setToolTipText("收起 / 展开月历");
        collapseButton.addActionListener(e -> toggleCollapsed());

        JPanel buttonWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 1));
        buttonWrap.setOpaque(false);
        buttonWrap.add(collapseButton);
        header.add(buttonWrap, BorderLayout.EAST);
        header.setPreferredSize(new Dimension(0, 92));
    }

    private void buildMonthSection() {
        monthSection.setOpaque(false);
        monthSection.setLayout(new BoxLayout(monthSection, BoxLayout.Y_AXIS));

        JPanel titleBar = new JPanel(new BorderLayout());
        titleBar.setOpaque(false);
        titleBar.setBorder(BorderFactory.createEmptyBorder(4, 20, 6, 12));
        titleBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        titleBar.setPreferredSize(new Dimension(0, 40));
        monthLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        monthLabel.setToolTipText("回到今天");
        monthLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                jumpToToday();
            }
        });
        titleBar.add(monthLabel, BorderLayout.WEST);

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        nav.setOpaque(false);
        FlatButton previous = new FlatButton("", FlatButton.Glyph.TRIANGLE_UP);
        FlatButton next = new FlatButton("", FlatButton.Glyph.TRIANGLE_DOWN);
        for (FlatButton button : new FlatButton[]{previous, next}) {
            button.setStyle(FlatButton.Style.GHOST);
            button.setPreferredSize(new Dimension(28, 28));
            button.setRadius(6);
        }
        previous.setToolTipText("上个月");
        next.setToolTipText("下个月");
        previous.addActionListener(e -> shiftMonth(-1));
        next.addActionListener(e -> shiftMonth(1));
        nav.add(previous);
        nav.add(next);
        titleBar.add(nav, BorderLayout.EAST);
        monthSection.add(titleBar);

        JPanel weekdays = new JPanel(new GridLayout(1, 7));
        weekdays.setOpaque(false);
        weekdays.setPreferredSize(new Dimension(0, 26));
        weekdays.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        for (String day : WEEKDAYS) {
            JLabel label = Theme.label(day, Font.PLAIN, 12, Theme.DIM);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            weekdays.add(label);
        }
        monthSection.add(weekdays);
        monthSection.add(grid);
    }

    @Override
    public Dimension getPreferredSize() {
        int height = header.getPreferredSize().height;
        if (monthSection.isVisible()) {
            height += monthSection.getPreferredSize().height;
        }
        return new Dimension(340, height);
    }

    private void toggleCollapsed() {
        collapsed = !collapsed;
        monthSection.setVisible(!collapsed);
        collapseButton.setGlyph(collapsed ? FlatButton.Glyph.CHEVRON_UP : FlatButton.Glyph.CHEVRON_DOWN);
        revalidate();
        Container parent = getParent();
        while (parent != null) {
            parent.revalidate();
            parent = parent.getParent();
        }
        repaint();
    }

    private void shiftMonth(int delta) {
        displayed = displayed.plusMonths(delta);
        selection = displayed.atDay(1);
        today = LocalDate.now();
        rebuildDays();
        updateMonthLabel();
        grid.repaint();
        if (listener != null) {
            listener.onMonthChanged(selection);
        }
    }

    private void jumpToToday() {
        LocalDate now = LocalDate.now();
        boolean monthChanged = !YearMonth.from(now).equals(displayed);
        today = now;
        selection = now;
        displayed = YearMonth.from(now);
        rebuildDays();
        updateMonthLabel();
        refreshToday();
        grid.repaint();
        if (listener != null) {
            if (monthChanged) {
                listener.onMonthChanged(now);
            } else {
                listener.onDateSelected(now);
            }
        }
    }

    private void rebuildDays() {
        grid.rebuild(displayed, today);
    }

    private void updateMonthLabel() {
        monthLabel.setText(displayed.getYear() + "年" + displayed.getMonthValue() + "月");
    }

    private static String formatDateHeader(LocalDate date) {
        String prefix;
        if (date.getYear() == LocalDate.now().getYear()) {
            prefix = date.getMonthValue() + "月" + date.getDayOfMonth() + "日";
        } else {
            prefix = date.getYear() + "年" + date.getMonthValue() + "月" + date.getDayOfMonth() + "日";
        }
        return prefix + ", " + WEEKDAY_FULL[date.getDayOfWeek().getValue() - 1];
    }

    private class MonthGrid extends JPanel {
        private final List<LocalDate> days = new ArrayList<>(42);
        private final String[] cellLabels = new String[42];
        private LocalDate hover;

        MonthGrid() {
            setOpaque(false);
            setPreferredSize(new Dimension(0, GRID_PREFERRED_HEIGHT));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            ToolTipManager.sharedInstance().registerComponent(this);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (e.getButton() != MouseEvent.BUTTON1) {
                        return;
                    }
                    LocalDate date = dateAt(e.getX(), e.getY());
                    if (date == null) {
                        return;
                    }
                    if (e.getClickCount() == 2) {
                        if (listener != null) {
                            listener.onAddEventRequested(date);
                        }
                        return;
                    }
                    selection = date;
                    boolean monthChanged = !YearMonth.from(date).equals(displayed);
                    if (monthChanged) {
                        displayed = YearMonth.from(date);
                        rebuildDays();
                        updateMonthLabel();
                        repaint();
                        if (listener != null) {
                            listener.onMonthChanged(date);
                        }
                    } else {
                        repaint();
                        if (listener != null) {
                            listener.onDateSelected(date);
                        }
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = null;
                    repaint();
                }
            });

            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    LocalDate date = dateAt(e.getX(), e.getY());
                    if (!java.util.Objects.equals(date, hover)) {
                        hover = date;
                        repaint();
                    }
                }
            });
        }

        void rebuild(YearMonth month, LocalDate currentToday) {
            days.clear();
            LocalDate first = month.atDay(1);
            LocalDate start = first.minusDays(first.getDayOfWeek().getValue() - 1L);
            for (int i = 0; i < 42; i++) {
                LocalDate date = start.plusDays(i);
                days.add(date);
                cellLabels[i] = LunarUtils.getCellLabel(date);
            }
            today = currentToday;
            repaint();
        }

        LocalDate dateAt(int x, int y) {
            if (days.size() != 42 || getWidth() <= 0 || getHeight() <= 0) {
                return null;
            }
            int col = x * 7 / getWidth();
            int row = y * 6 / getHeight();
            if (col < 0 || col > 6 || row < 0 || row > 5) {
                return null;
            }
            return days.get(row * 7 + col);
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            LocalDate date = dateAt(event.getX(), event.getY());
            if (date == null) {
                return null;
            }
            int count = eventColors.getOrDefault(date, Collections.emptyList()).size();
            String text = date.getYear() + "年" + date.getMonthValue() + "月" + date.getDayOfMonth() + "日 "
                    + WEEKDAY_FULL[date.getDayOfWeek().getValue() - 1] + " · "
                    + LunarUtils.getSimplifiedLunarDateString(date);
            if (count > 0) {
                text += " · " + count + " 个日程";
            }
            return text;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (days.size() != 42) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();
            double cellW = width / 7.0;
            double cellH = height / 6.0;
            Font dayFont = Theme.font(Font.BOLD, 15);
            Font lunarFont = Theme.font(Font.PLAIN, 10);

            for (int i = 0; i < 42; i++) {
                LocalDate date = days.get(i);
                int col = i % 7;
                int row = i / 7;
                int x = (int) Math.round(col * cellW);
                int y = (int) Math.round(row * cellH);
                int w = (int) Math.round((col + 1) * cellW) - x;
                int h = (int) Math.round((row + 1) * cellH) - y;
                boolean inMonth = date.getMonth() == displayed.getMonth() && date.getYear() == displayed.getYear();
                boolean isToday = date.equals(today);
                boolean isSelected = date.equals(selection);

                if (isSelected && !isToday) {
                    g2.setColor(new Color(0x35, 0x35, 0x35));
                    g2.fillRoundRect(x + 5, y + 4, w - 10, h - 8, 9, 9);
                } else if (date.equals(hover) && !isToday) {
                    g2.setColor(new Color(0x31, 0x31, 0x31));
                    g2.fillRoundRect(x + 5, y + 4, w - 10, h - 8, 9, 9);
                }

                int centerX = x + w / 2;
                int centerY = y + h / 2;
                Color dayColor;
                Color lunarColor;
                if (isToday) {
                    int diameter = Math.min(46, Math.min(w - 8, h - 14));
                    int top = centerY - diameter / 2 - 3;
                    g2.setColor(Theme.ACCENT);
                    g2.fillOval(centerX - diameter / 2, top, diameter, diameter);
                    dayColor = Theme.ON_ACCENT;
                    lunarColor = Theme.ON_ACCENT;
                } else {
                    dayColor = inMonth ? Theme.TEXT : new Color(0x6A, 0x6A, 0x6A);
                    lunarColor = inMonth ? Theme.MUTED : new Color(0x58, 0x58, 0x58);
                }

                g2.setFont(dayFont);
                FontMetrics dayMetrics = g2.getFontMetrics();
                String dayText = String.valueOf(date.getDayOfMonth());
                int dayBaseline = isToday ? centerY - 4 : centerY + 1;
                g2.setColor(dayColor);
                g2.drawString(dayText, centerX - dayMetrics.stringWidth(dayText) / 2, dayBaseline);

                g2.setFont(lunarFont);
                FontMetrics lunarMetrics = g2.getFontMetrics();
                String label = cellLabels[i] == null ? "" : cellLabels[i];
                int lunarBaseline = isToday ? centerY + 12 : centerY + 16;
                g2.setColor(lunarColor);
                g2.drawString(label, centerX - lunarMetrics.stringWidth(label) / 2, lunarBaseline);

                List<Color> colors = eventColors.get(date);
                if (colors != null && !colors.isEmpty()) {
                    int shown = Math.min(3, colors.size());
                    int dotY = y + h - 8;
                    int totalWidth = shown * 6 - 2;
                    int startX = centerX - totalWidth / 2;
                    for (int d = 0; d < shown; d++) {
                        g2.setColor(colors.get(d));
                        g2.fillOval(startX + d * 6, dotY, 4, 4);
                    }
                }
            }
            g2.dispose();
        }
    }

    /** 供主界面构建事件圆点用。 */
    public static Map<LocalDate, List<Color>> emptyColorMap() {
        return new HashMap<>();
    }
}
