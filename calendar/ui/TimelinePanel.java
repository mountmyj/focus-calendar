package calendar.ui;

import calendar.model.Event;
import calendar.utils.DateTimeUtils;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 自绘日/周时间轴：固定日期表头 + 可滚动时间网格，事件块与当前时间线统一绘制。
 */
public class TimelinePanel extends JPanel {
    public interface Listener {
        void onEditEvent(Event event);
    }

    private static final int HOUR_HEIGHT = 56;
    private static final int HEADER_HEIGHT = 46;
    private static final int GUTTER_WIDTH = 58;
    private static final int MIN_EVENT_HEIGHT = 22;
    private static final int SCROLLBAR_WIDTH = 11;

    private final Header header = new Header();
    private final AllDayBand allDayBand = new AllDayBand();
    private final Canvas canvas = new Canvas();
    private final JScrollPane scroll;
    private List<LocalDate> days = new ArrayList<>();
    private boolean weekMode;
    private String lastKey = "";
    private Listener listener;

    public TimelinePanel() {
        super(new BorderLayout());
        setOpaque(false);

        header.setOpaque(true);
        header.setBackground(Theme.CARD);
        header.setPreferredSize(new Dimension(0, HEADER_HEIGHT));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(header, BorderLayout.NORTH);
        top.add(allDayBand, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        scroll = Theme.scroll(canvas, Theme.CARD);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        scroll.getVerticalScrollBar().setUnitIncrement(28);
        add(scroll, BorderLayout.CENTER);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
        canvas.setListener(listener);
    }

    public void setModel(List<LocalDate> newDays, List<Event> events, boolean week) {
        this.days = new ArrayList<>(newDays);
        this.weekMode = week;
        List<Event> timed = new ArrayList<>();
        List<Event> allDay = new ArrayList<>();
        if (events != null) {
            for (Event event : events) {
                if (event.getStartTime() == null) {
                    continue;
                }
                if (event.isAllDay()) {
                    allDay.add(event);
                } else {
                    timed.add(event);
                }
            }
        }
        header.repaint();
        allDayBand.setModel(days, allDay, week);
        canvas.setModel(timed, week);
        String key = week + ":" + days;
        if (!key.equals(lastKey)) {
            lastKey = key;
            int hour = initialScrollHour(timed);
            SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(hour * HOUR_HEIGHT));
        }
    }

    private int initialScrollHour(List<Event> events) {
        LocalDate today = LocalDate.now();
        LocalDate first = days.isEmpty() ? today : days.get(0);
        boolean todayVisible = days.contains(today);
        LocalDateTime earliest = null;
        if (events != null) {
            for (Event event : events) {
                LocalDateTime start = event.getStartTime();
                if (start == null) {
                    continue;
                }
                if (weekMode ? days.contains(start.toLocalDate()) : start.toLocalDate().equals(first)) {
                    if (earliest == null || start.isBefore(earliest)) {
                        earliest = start;
                    }
                }
            }
        }
        int hour;
        if (todayVisible) {
            hour = LocalTime.now().getHour() - 1;
            if (earliest != null && earliest.toLocalDate().equals(today)
                    && earliest.getHour() < LocalTime.now().getHour()) {
                hour = earliest.getHour() - 1;
            }
        } else if (earliest != null) {
            hour = earliest.getHour() - 1;
        } else {
            hour = 7;
        }
        return Math.max(0, Math.min(23, hour));
    }

    private static String weekdayShort(int value) {
        return "周" + "一二三四五六日".charAt(value - 1);
    }

    /** 时间轴顶部的全天事件带，避免 24 小时事件块遮挡其他日程。 */
    private class AllDayBand extends JPanel {
        private List<Event> events = new ArrayList<>();
        private boolean week;
        private final List<Chip> chips = new ArrayList<>();

        AllDayBand() {
            setOpaque(true);
            setBackground(Theme.CARD);
            setVisible(false);
            ToolTipManager.sharedInstance().registerComponent(this);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() < 2) {
                        return;
                    }
                    for (Chip chip : chips) {
                        if (chip.bounds.contains(e.getPoint())) {
                            if (listener != null) {
                                listener.onEditEvent(chip.event);
                            }
                            return;
                        }
                    }
                }
            });
        }

        void setModel(List<LocalDate> modelDays, List<Event> modelEvents, boolean weekMode) {
            this.events = new ArrayList<>(modelEvents);
            this.week = weekMode;
            this.chips.clear();
            if (events.isEmpty()) {
                setVisible(false);
                setPreferredSize(new Dimension(0, 0));
            } else if (weekMode) {
                int rows = 1;
                for (LocalDate day : modelDays) {
                    int count = 0;
                    for (Event event : events) {
                        if (event.getStartTime().toLocalDate().equals(day)) {
                            count++;
                        }
                    }
                    rows = Math.max(rows, Math.min(2, count));
                }
                setVisible(true);
                setPreferredSize(new Dimension(0, rows * 22 + 8));
            } else {
                setVisible(true);
                setPreferredSize(new Dimension(0, 30));
            }
            revalidate();
            repaint();
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            for (Chip chip : chips) {
                if (chip.bounds.contains(event.getPoint())) {
                    return chip.event.getTitle() + " · 全天 · 双击编辑";
                }
            }
            return null;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            chips.clear();
            if (events.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth() - SCROLLBAR_WIDTH;
            int height = getHeight();
            g2.setFont(Theme.font(Font.PLAIN, 11));
            g2.setColor(Theme.DIM);
            g2.drawString("全天", 8, Math.min(height - 4, 19));

            if (week) {
                int columns = Math.max(1, days.size());
                double columnWidth = (width - GUTTER_WIDTH) / (double) columns;
                int[] rowIndex = new int[columns];
                for (Event event : events) {
                    int index = days.indexOf(event.getStartTime().toLocalDate());
                    if (index < 0 || rowIndex[index] >= 2) {
                        continue;
                    }
                    int x = (int) (GUTTER_WIDTH + columnWidth * index) + 2;
                    int chipWidth = Math.max(12, (int) columnWidth - 4);
                    int y = 5 + rowIndex[index] * 22;
                    drawChip(g2, event, x, y, chipWidth, 18);
                    rowIndex[index]++;
                }
            } else {
                int x = GUTTER_WIDTH + 8;
                int limit = width - 6;
                int shown = 0;
                for (Event event : events) {
                    String title = event.getTitle() == null || event.getTitle().isEmpty()
                            ? "全天" : event.getTitle();
                    g2.setFont(Theme.font(Font.PLAIN, 11));
                    int chipWidth = Math.min(180, g2.getFontMetrics().stringWidth(title) + 18);
                    if (x + chipWidth > limit) {
                        g2.setFont(Theme.font(Font.PLAIN, 11));
                        g2.setColor(Theme.MUTED);
                        g2.drawString("+" + (events.size() - shown), x, 19);
                        break;
                    }
                    drawChip(g2, event, x, 5, chipWidth, 20);
                    x += chipWidth + 6;
                    shown++;
                }
            }

            g2.setColor(Theme.LINE);
            g2.drawLine(0, height - 1, getWidth(), height - 1);
            g2.dispose();
        }

        private void drawChip(Graphics2D g2, Event event, int x, int y, int width, int height) {
            Color color = Theme.eventColor(event.getColor(), event.getTitle());
            g2.setColor(color);
            g2.fillRoundRect(x, y, width, height, 5, 5);
            g2.setColor(Theme.contrast(color));
            g2.setFont(Theme.font(Font.PLAIN, 10));
            String title = event.getTitle() == null || event.getTitle().isEmpty()
                    ? "全天" : event.getTitle();
            String text = truncate(g2, title, width - 10);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, x + 5, y + (height + fm.getAscent() - fm.getDescent()) / 2);
            chips.add(new Chip(event, new Rectangle(x, y, width, height)));
        }

        private String truncate(Graphics2D g2, String text, int maxWidth) {
            if (g2.getFontMetrics().stringWidth(text) <= maxWidth) {
                return text;
            }
            String value = text;
            while (value.length() > 1 && g2.getFontMetrics().stringWidth(value + "…") > maxWidth) {
                value = value.substring(0, value.length() - 1);
            }
            return value + "…";
        }
    }

    private static class Chip {
        final Event event;
        final Rectangle bounds;

        Chip(Event event, Rectangle bounds) {
            this.event = event;
            this.bounds = bounds;
        }
    }

    private static class LayoutItem {
        final Event event;
        final LocalDateTime start;
        final LocalDateTime end;
        final int day;
        int lane;
        int laneCount = 1;

        LayoutItem(Event event, LocalDateTime start, LocalDateTime end, int day) {
            this.event = event;
            this.start = start;
            this.end = end;
            this.day = day;
        }
    }

    private class Header extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth() - SCROLLBAR_WIDTH;
            LocalDate today = LocalDate.now();
            int columns = Math.max(1, days.size());
            double columnWidth = (width - GUTTER_WIDTH) / (double) columns;

            if (weekMode) {
                for (int i = 0; i < days.size(); i++) {
                    LocalDate date = days.get(i);
                    int centerX = (int) (GUTTER_WIDTH + columnWidth * i + columnWidth / 2);
                    boolean isToday = date.equals(today);
                    g2.setFont(Theme.font(Font.PLAIN, 11));
                    String weekday = weekdayShort(date.getDayOfWeek().getValue());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.setColor(isToday ? Theme.ACCENT : Theme.DIM);
                    g2.drawString(weekday, centerX - fm.stringWidth(weekday) / 2, 16);

                    g2.setFont(Theme.font(Font.BOLD, 14));
                    String text = String.valueOf(date.getDayOfMonth());
                    fm = g2.getFontMetrics();
                    g2.setColor(isToday ? Theme.TEXT : Theme.MUTED);
                    g2.drawString(text, centerX - fm.stringWidth(text) / 2, 35);
                    if (isToday) {
                        g2.setColor(Theme.ACCENT);
                        g2.fillOval(centerX - 2, 40, 4, 4);
                    }
                }
            } else if (!days.isEmpty()) {
                LocalDate date = days.get(0);
                String text = date.getMonthValue() + "月" + date.getDayOfMonth() + "日 · 星期"
                        + "一二三四五六日".charAt(date.getDayOfWeek().getValue() - 1);
                g2.setFont(Theme.font(Font.BOLD, 13));
                g2.setColor(Theme.MUTED);
                g2.drawString(text, GUTTER_WIDTH + 8, 27);
                if (date.equals(today)) {
                    g2.setFont(Theme.font(Font.PLAIN, 11));
                    g2.setColor(Theme.ACCENT);
                    g2.drawString("今天", width - 40, 27);
                }
            }

            g2.setColor(Theme.LINE);
            g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            g2.dispose();
        }
    }

    private class Canvas extends JPanel implements Scrollable {
        private List<Event> events = new ArrayList<>();
        private final List<Block> blocks = new ArrayList<>();
        private boolean week;
        private Event hovered;
        private Event selected;
        private Listener listener;

        Canvas() {
            setOpaque(true);
            setBackground(Theme.CARD);
            ToolTipManager.sharedInstance().registerComponent(this);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    Block block = blockAt(e.getPoint());
                    if (block == null) {
                        selected = null;
                        repaint();
                        return;
                    }
                    if (e.getClickCount() == 2) {
                        if (listener != null) {
                            listener.onEditEvent(block.event);
                        }
                    } else {
                        selected = block.event;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = null;
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    repaint();
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    Block block = blockAt(e.getPoint());
                    Event event = block == null ? null : block.event;
                    if (event != hovered) {
                        hovered = event;
                        setCursor(Cursor.getPredefinedCursor(
                                event == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
                        repaint();
                    }
                }
            });
        }

        void setListener(Listener listener) {
            this.listener = listener;
        }

        void setModel(List<Event> events, boolean week) {
            this.events = new ArrayList<>();
            for (Event event : events) {
                if (!event.isAllDay()) {
                    this.events.add(event);
                }
            }
            this.week = week;
            this.hovered = null;
            this.selected = null;
            revalidate();
            repaint();
        }

        private Block blockAt(Point point) {
            for (int i = blocks.size() - 1; i >= 0; i--) {
                Block block = blocks.get(i);
                if (block.bounds.contains(point)) {
                    return block;
                }
            }
            return null;
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            Block block = blockAt(event.getPoint());
            if (block == null) {
                return null;
            }
            Event e = block.event;
            String time = e.isAllDay() ? "全天"
                    : DateTimeUtils.formatTime(e.getStartTime().toLocalTime()) + " – "
                    + DateTimeUtils.formatTime(e.getEndTime().toLocalTime());
            return e.getTitle() + " · " + time + " · 双击编辑";
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(600, HOUR_HEIGHT * 24);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return new Dimension(680, 280);
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 28;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(56, visibleRect.height - 56);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            blocks.clear();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();
            int columns = Math.max(1, days.size());
            double columnWidth = (width - GUTTER_WIDTH) / (double) columns;

            paintGrid(g2, width, height, columnWidth);
            paintEvents(g2, columnWidth);
            paintCurrentTime(g2, columnWidth);
            g2.dispose();
        }

        private void paintGrid(Graphics2D g2, int width, int height, double columnWidth) {
            for (int hour = 0; hour <= 24; hour++) {
                int y = hour * HOUR_HEIGHT;
                if (hour < 24) {
                    g2.setColor(Theme.LINE_SOFT);
                    g2.drawLine(GUTTER_WIDTH, y, width, y);
                    g2.setFont(Theme.font(Font.PLAIN, 11));
                    g2.setColor(Theme.DIM);
                    g2.drawString(String.format("%02d:00", hour), 12, y + 14);
                }
            }
            if (week) {
                g2.setColor(Theme.LINE_SOFT);
                for (int i = 0; i <= days.size(); i++) {
                    int x = (int) Math.round(GUTTER_WIDTH + columnWidth * i);
                    g2.drawLine(x, 0, x, height);
                }
            }
        }

        private void paintEvents(Graphics2D g2, double columnWidth) {
            List<LayoutItem> items = new ArrayList<>();
            for (Event event : events) {
                LocalDateTime start = event.getStartTime();
                if (start == null) {
                    continue;
                }
                int dayIndex = days.indexOf(start.toLocalDate());
                if (dayIndex < 0) {
                    continue;
                }
                items.add(new LayoutItem(event, start, start.plus(event.getDuration()), dayIndex));
            }
            items.sort(java.util.Comparator.comparingInt((LayoutItem item) -> item.day)
                    .thenComparing(item -> item.start)
                    .thenComparing(item -> item.end));

            int index = 0;
            while (index < items.size()) {
                int day = items.get(index).day;
                int start = index;
                while (index < items.size() && items.get(index).day == day) {
                    index++;
                }
                layoutDay(items.subList(start, index));
            }

            for (LayoutItem item : items) {
                Event event = item.event;
                int minutes = item.start.getHour() * 60 + item.start.getMinute();
                int y = minutes * HOUR_HEIGHT / 60;
                int durationMinutes = (int) Math.max(1, event.getDuration().toMinutes());
                int blockHeight = Math.max(MIN_EVENT_HEIGHT, durationMinutes * HOUR_HEIGHT / 60);

                int columnStart = (int) Math.round(GUTTER_WIDTH + item.day * columnWidth);
                int columnPixels = (int) Math.round(columnWidth);
                int laneCount = Math.max(1, item.laneCount);
                int laneWidth = Math.max(16, (columnPixels - 6) / laneCount);
                int x = columnStart + 3 + item.lane * laneWidth;
                int blockWidth = Math.max(14, laneWidth - 2);
                Rectangle bounds = new Rectangle(x, y + 1, blockWidth, blockHeight - 2);

                Color base = Theme.eventColor(event.getColor(), event.getTitle());
                g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 235));
                g2.fill(new RoundRectangle2D.Double(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6));

                if (event == hovered || event == selected) {
                    g2.setColor(Theme.ACCENT);
                    g2.setStroke(new java.awt.BasicStroke(event == selected ? 2f : 1.2f));
                    g2.draw(new RoundRectangle2D.Double(bounds.x + 0.5, bounds.y + 0.5,
                            bounds.width - 1, bounds.height - 1, 6, 6));
                }

                Color textColor = Theme.contrast(base);
                java.awt.Shape oldClip = g2.getClip();
                g2.clip(new RoundRectangle2D.Double(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6));
                g2.setColor(textColor);
                g2.setFont(Theme.font(Font.BOLD, 11));
                g2.drawString(ellipsize(g2, event.getTitle(), bounds.width - 10), bounds.x + 6, bounds.y + 14);
                if (blockHeight >= 34 && bounds.width >= 58) {
                    g2.setFont(Theme.font(Font.PLAIN, 9));
                    String time = DateTimeUtils.formatTime(item.start.toLocalTime()) + " - "
                            + DateTimeUtils.formatTime(item.end.toLocalTime());
                    g2.drawString(ellipsize(g2, time, bounds.width - 10), bounds.x + 6, bounds.y + 26);
                }
                g2.setClip(oldClip);

                blocks.add(new Block(event, bounds));
            }
        }

        /** 把同一天内重叠的日程分配到并列车道，避免文字互相覆盖。 */
        private void layoutDay(List<LayoutItem> dayItems) {
            List<LayoutItem> cluster = new ArrayList<>();
            List<LocalDateTime> laneEnds = new ArrayList<>();
            LocalDateTime clusterEnd = null;
            for (LayoutItem item : dayItems) {
                if (clusterEnd != null && item.start.isAfter(clusterEnd)) {
                    int count = laneEnds.size();
                    for (LayoutItem member : cluster) {
                        member.laneCount = count;
                    }
                    cluster.clear();
                    laneEnds.clear();
                    clusterEnd = null;
                }
                int lane = 0;
                while (lane < laneEnds.size() && laneEnds.get(lane).isAfter(item.start)) {
                    lane++;
                }
                if (lane == laneEnds.size()) {
                    laneEnds.add(item.end);
                } else {
                    laneEnds.set(lane, item.end);
                }
                item.lane = lane;
                cluster.add(item);
                if (clusterEnd == null || item.end.isAfter(clusterEnd)) {
                    clusterEnd = item.end;
                }
            }
            int count = laneEnds.size();
            for (LayoutItem member : cluster) {
                member.laneCount = count;
            }
        }

        private void paintCurrentTime(Graphics2D g2, double columnWidth) {
            LocalTime now = LocalTime.now();
            int index = days.indexOf(LocalDate.now());
            if (index < 0) {
                return;
            }
            int y = (now.getHour() * 60 + now.getMinute()) * HOUR_HEIGHT / 60;
            int startX = (int) Math.round(GUTTER_WIDTH + columnWidth * index);
            int endX = (int) Math.round(GUTTER_WIDTH + columnWidth * (index + 1));
            g2.setColor(Theme.DANGER);
            g2.setStroke(new java.awt.BasicStroke(1.4f));
            g2.drawLine(startX, y, endX, y);
            g2.fillOval(startX - 2, y - 2, 5, 5);
        }
    }

    private static String ellipsize(Graphics2D g2, String text, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (text == null) {
            return "";
        }
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        int ellipsisWidth = fm.stringWidth(ellipsis);
        StringBuilder builder = new StringBuilder();
        int current = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int charWidth = fm.charWidth(c);
            if (current + charWidth + ellipsisWidth > maxWidth) {
                break;
            }
            builder.append(c);
            current += charWidth;
        }
        return builder.append(ellipsis).toString();
    }

    private static class Block {
        final Event event;
        final Rectangle bounds;

        Block(Event event, Rectangle bounds) {
            this.event = event;
            this.bounds = bounds;
        }
    }
}
