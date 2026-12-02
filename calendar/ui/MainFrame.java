package calendar.ui;

import calendar.model.Event;
import calendar.model.Reminder;
import calendar.service.CalendarService;
import calendar.service.ReminderService;
import calendar.service.StorageService;
import calendar.utils.DateTimeUtils;
import calendar.utils.Logger;
import calendar.utils.LunarUtils;
import javax.swing.AbstractListModel;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 主窗口：左侧为 Windows 11 深色日程浮出控件（月历 + 专注栏），右侧为日程列表与日/周时间轴。
 * 专注会话支持暂停、恢复、到点提醒与重启续接。
 */
public class MainFrame extends JFrame {
    private final CalendarService calendarService = CalendarService.getInstance();
    private final StorageService storageService = StorageService.getInstance();
    private final ReminderService reminderService = ReminderService.getInstance();
    private final Logger logger = Logger.getInstance();
    private final FocusSession focusSession = new FocusSession();

    private final EventListModel eventListModel = new EventListModel();
    private JList<Event> eventList;
    private CardLayout agendaCards;
    private JPanel agendaBody;
    private JLabel agendaCountLabel;
    private JLabel selectedDateLabel;
    private JLabel selectedLunarLabel;
    private JLabel statusLabel;
    private JLabel statsLabel;
    private JLabel timelineTitle;
    private FlatButton focusPill;
    private FlatButton dayButton;
    private FlatButton weekButton;

    private MonthCalendar monthCalendar;
    private FocusPanel focusPanel;
    private FocusView focusView;
    private TimelinePanel timeline;
    private CardLayout rightCards;
    private JPanel rightCardsPanel;

    private Timer focusTicker;
    private boolean completionDialogOpen;
    private LocalDate currentDate = LocalDate.now();
    private LocalDate lastKnownToday = LocalDate.now();
    private boolean weekMode;
    private int agendaCount;

    public MainFrame() {
        super("日历");
        applyUiDefaults();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 760);
        setMinimumSize(new Dimension(1040, 680));
        getContentPane().setBackground(Theme.WINDOW);
        setLayout(new BorderLayout());

        initComponents();
        loadEvents();
        refreshAll();
        focusSession.addListener(this::onFocusStateChanged);
        if (focusSession.getState() == FocusSession.State.RUNNING) {
            startFocusTicker();
        }
        refreshFocusWidgets();
        restoreFocusStatus();
        revalidate();
        setLocationRelativeTo(null);

        addWindowFocusListener(new WindowFocusListener() {
            @Override
            public void windowGainedFocus(WindowEvent e) {
                LocalDate today = LocalDate.now();
                monthCalendar.refreshToday();
                if (!today.equals(lastKnownToday)) {
                    lastKnownToday = today;
                    refreshMonthEvents();
                    refreshTimeline();
                }
            }

            @Override
            public void windowLostFocus(WindowEvent e) {
                // 无需处理
            }
        });

        if (focusSession.consumeRestoredCompletion()) {
            SwingUtilities.invokeLater(() -> {
                if ((getExtendedState() & JFrame.ICONIFIED) != 0) {
                    setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
                }
                toFront();
                showCompletionDialog(true);
            });
        }
    }

    private void applyUiDefaults() {
        UIManager.put("ToolTip.background", Theme.CARD);
        UIManager.put("ToolTip.foreground", Theme.TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(Theme.LINE));
        UIManager.put("ToolTip.font", Theme.font(Font.PLAIN, 12));
        UIManager.put("PopupMenu.background", Theme.CARD);
        UIManager.put("PopupMenu.foreground", Theme.TEXT);
        UIManager.put("MenuItem.background", Theme.CARD);
        UIManager.put("MenuItem.foreground", Theme.TEXT);
        UIManager.put("MenuItem.selectionBackground", Theme.CONTROL);
        UIManager.put("MenuItem.selectionForeground", Theme.TEXT);
    }

    // ------------------------------------------------------------------ 布局

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WINDOW);
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        setContentPane(root);

        monthCalendar = new MonthCalendar();
        monthCalendar.setListener(new MonthCalendar.Listener() {
            @Override
            public void onDateSelected(LocalDate date) {
                currentDate = date;
                refreshAgenda();
                refreshTimeline();
                updateHeader();
                updateStats();
            }

            @Override
            public void onMonthChanged(LocalDate selection) {
                currentDate = selection;
                refreshAll();
            }

            @Override
            public void onAddEventRequested(LocalDate date) {
                addNewEvent(date);
            }
        });

        focusPanel = new FocusPanel(focusSession, this::showFocusView);
        Theme.RoundedPanel flyout = new Theme.RoundedPanel(new BorderLayout(), Theme.CARD, Theme.LINE, 12);
        flyout.add(monthCalendar, BorderLayout.NORTH);
        flyout.add(focusPanel, BorderLayout.SOUTH);

        JPanel leftColumn = new JPanel(new BorderLayout());
        leftColumn.setOpaque(false);
        leftColumn.setPreferredSize(new Dimension(388, 0));
        leftColumn.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 16));
        leftColumn.add(flyout, BorderLayout.NORTH);

        JLabel tip = Theme.label("双击日期添加日程 · 点击月份标题回到今天", Font.PLAIN, 11, Theme.DIM);
        JPanel tipWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 8));
        tipWrap.setOpaque(false);
        tipWrap.add(tip);
        leftColumn.add(tipWrap, BorderLayout.CENTER);
        root.add(leftColumn, BorderLayout.WEST);

        rightCards = new CardLayout();
        rightCardsPanel = new JPanel(rightCards);
        rightCardsPanel.setOpaque(false);
        JPanel workspace = createWorkspace();
        focusView = new FocusView(focusSession, this::showWorkspace);
        rightCardsPanel.add(workspace, "work");
        rightCardsPanel.add(focusView, "focus");
        root.add(rightCardsPanel, BorderLayout.CENTER);
    }

    private JPanel createWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setOpaque(false);
        workspace.add(createWorkspaceHeader(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(wrapAgendaCard(), BorderLayout.NORTH);
        body.add(createTimelineCard(), BorderLayout.CENTER);
        workspace.add(body, BorderLayout.CENTER);
        workspace.add(createStatusBar(), BorderLayout.SOUTH);
        return workspace;
    }

    private JPanel createWorkspaceHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(4, 4, 16, 4));
        header.setPreferredSize(new Dimension(0, 96));

        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        selectedDateLabel = Theme.label("", Font.BOLD, 24, Theme.TEXT);
        selectedLunarLabel = Theme.label("", Font.PLAIN, 13, Theme.MUTED);
        selectedDateLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        selectedLunarLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(selectedDateLabel);
        texts.add(Box.createVerticalStrut(4));
        texts.add(selectedLunarLabel);
        header.add(texts, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

        focusPill = new FlatButton("");
        focusPill.setStyle(FlatButton.Style.GHOST);
        focusPill.setTextColor(Theme.ACCENT);
        focusPill.setFont(Theme.font(Font.BOLD, 12));
        focusPill.setPreferredSize(new Dimension(116, 32));
        focusPill.setVisible(false);
        focusPill.addActionListener(e -> showFocusView());
        actions.add(focusPill);

        FlatButton todayButton = new FlatButton("今天");
        todayButton.setStyle(FlatButton.Style.GHOST);
        todayButton.setPreferredSize(new Dimension(62, 34));
        todayButton.addActionListener(e -> selectToday());
        actions.add(todayButton);

        FlatButton addButton = new FlatButton("新建事件", FlatButton.Glyph.PLUS);
        addButton.setStyle(FlatButton.Style.DARK);
        addButton.setPreferredSize(new Dimension(112, 34));
        addButton.setFont(Theme.font(Font.BOLD, 13));
        addButton.addActionListener(e -> addNewEvent(currentDate));
        actions.add(addButton);

        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel wrapAgendaCard() {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 0));
        wrap.setPreferredSize(new Dimension(0, 264));
        wrap.add(createAgendaCard(), BorderLayout.CENTER);
        return wrap;
    }

    private JPanel createAgendaCard() {
        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(), Theme.CARD, null, 10);
        card.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 10));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        head.add(Theme.label("日程", Font.BOLD, 14, Theme.TEXT), BorderLayout.WEST);
        agendaCountLabel = Theme.label("0 项", Font.PLAIN, 12, Theme.DIM);
        head.add(agendaCountLabel, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        eventList = new JList<>(eventListModel);
        Theme.styleList(eventList, Theme.CARD);
        eventList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        eventList.setCellRenderer(new EventListCellRenderer());
        eventList.setFixedCellHeight(58);
        eventList.setComponentPopupMenu(createEventPopupMenu());
        eventList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateStatus();
            }
        });
        eventList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                selectEventUnderMouse(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                selectEventUnderMouse(e);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && eventList.getSelectedValue() != null) {
                    editEvent(eventList.getSelectedValue());
                }
            }

            private void selectEventUnderMouse(MouseEvent e) {
                if (!SwingUtilities.isRightMouseButton(e)) {
                    return;
                }
                int index = eventList.locationToIndex(e.getPoint());
                if (index < 0) {
                    return;
                }
                java.awt.Rectangle bounds = eventList.getCellBounds(index, index);
                if (bounds != null && bounds.contains(e.getPoint())
                        && !eventList.isSelectedIndex(index)) {
                    eventList.setSelectedIndex(index);
                    eventList.requestFocusInWindow();
                }
            }
        });

        JScrollPane scroll = Theme.scroll(eventList, Theme.CARD);

        JPanel empty = new JPanel();
        empty.setOpaque(false);
        empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
        empty.add(Box.createVerticalGlue());
        JLabel emptyTitle = Theme.label("这一天还没有日程", Font.PLAIN, 13, Theme.MUTED);
        emptyTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel emptyHint = Theme.label("双击日历日期，或点击右上角“新建事件”", Font.PLAIN, 11, Theme.DIM);
        emptyHint.setAlignmentX(Component.CENTER_ALIGNMENT);
        empty.add(emptyTitle);
        empty.add(Box.createVerticalStrut(6));
        empty.add(emptyHint);
        empty.add(Box.createVerticalGlue());

        agendaCards = new CardLayout();
        agendaBody = new JPanel(agendaCards);
        agendaBody.setOpaque(false);
        agendaBody.add(scroll, "list");
        agendaBody.add(empty, "empty");
        card.add(agendaBody, BorderLayout.CENTER);
        return card;
    }

    private JPanel createTimelineCard() {
        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(), Theme.CARD, null, 10);
        card.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 8));

        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.setBorder(BorderFactory.createEmptyBorder(2, 4, 4, 2));
        toolbar.setPreferredSize(new Dimension(0, 40));
        timelineTitle = Theme.label("今日时间轴", Font.BOLD, 13, Theme.TEXT);
        toolbar.add(timelineTitle, BorderLayout.WEST);

        JPanel segmented = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 2));
        segmented.setOpaque(false);
        dayButton = new FlatButton("日");
        weekButton = new FlatButton("周");
        for (FlatButton button : new FlatButton[]{dayButton, weekButton}) {
            button.setPreferredSize(new Dimension(40, 26));
            button.setFont(Theme.font(Font.BOLD, 12));
            button.setRadius(6);
            button.setHorizontalPadding(6);
        }
        dayButton.addActionListener(e -> setWeekMode(false));
        weekButton.addActionListener(e -> setWeekMode(true));
        segmented.add(dayButton);
        segmented.add(weekButton);
        toolbar.add(segmented, BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        timeline = new TimelinePanel();
        timeline.setListener(this::editEvent);
        card.add(timeline, BorderLayout.CENTER);
        return card;
    }

    private JPanel createStatusBar() {
        JPanel status = new JPanel(new BorderLayout());
        status.setOpaque(false);
        status.setBorder(BorderFactory.createEmptyBorder(6, 8, 0, 6));
        status.setPreferredSize(new Dimension(0, 34));
        statusLabel = Theme.label("就绪", Font.PLAIN, 12, Theme.MUTED);
        statsLabel = Theme.label("", Font.PLAIN, 12, Theme.DIM);
        status.add(statusLabel, BorderLayout.WEST);
        status.add(statsLabel, BorderLayout.EAST);
        return status;
    }

    // ------------------------------------------------------------------ 刷新

    private void refreshAll() {
        refreshMonthEvents();
        refreshAgenda();
        refreshTimeline();
        updateHeader();
        updateStats();
    }

    private void refreshMonthEvents() {
        YearMonth month = monthCalendar.getDisplayedMonth();
        LocalDate from = month.atDay(1).minusDays(7);
        LocalDate to = month.atEndOfMonth().plusDays(7);
        List<Event> events = calendarService.getEventsInRange(from, to);
        Map<LocalDate, List<Color>> colors = new HashMap<>();
        for (Event event : events) {
            Color color = Theme.eventColor(event.getColor(), event.getTitle());
            LocalDate start = event.getStartTime().toLocalDate();
            LocalDate end = event.getEndTime().toLocalDate();
            if (end.isBefore(start)) {
                end = start;
            }
            LocalDate day = start.isBefore(from) ? from : start;
            LocalDate limit = end.isAfter(to) ? to : end;
            while (!day.isAfter(limit)) {
                List<Color> list = colors.get(day);
                if (list == null) {
                    list = new ArrayList<>();
                    colors.put(day, list);
                }
                if (list.size() < 3) {
                    list.add(color);
                }
                day = day.plusDays(1);
            }
        }
        monthCalendar.setEventColors(colors);
    }

    private void refreshAgenda() {
        List<Event> events = calendarService.getEventsByDate(currentDate);
        eventListModel.setEvents(events);
        agendaCount = events.size();
        agendaCountLabel.setText(agendaCount + " 项");
        agendaCards.show(agendaBody, events.isEmpty() ? "empty" : "list");
        eventList.clearSelection();
        updateStatus();
        updateStats();
    }

    private void refreshTimeline() {
        List<LocalDate> days;
        List<Event> events;
        if (weekMode) {
            days = DateTimeUtils.getWeekDays(currentDate);
            events = calendarService.getEventsByWeek(currentDate);
            timelineTitle.setText("本周时间轴");
        } else {
            days = Collections.singletonList(currentDate);
            events = calendarService.getEventsByDate(currentDate);
            timelineTitle.setText("今日时间轴");
        }
        timeline.setModel(days, events, weekMode);
        updateSegmentedButtons();
    }

    private void updateSegmentedButtons() {
        dayButton.setStyle(weekMode ? FlatButton.Style.GHOST : FlatButton.Style.DARK);
        weekButton.setStyle(weekMode ? FlatButton.Style.DARK : FlatButton.Style.GHOST);
        dayButton.setTextColor(weekMode ? Theme.MUTED : Theme.TEXT);
        weekButton.setTextColor(weekMode ? Theme.TEXT : Theme.MUTED);
        dayButton.repaint();
        weekButton.repaint();
    }

    private void updateHeader() {
        String text;
        if (currentDate.getYear() == LocalDate.now().getYear()) {
            text = currentDate.getMonthValue() + "月" + currentDate.getDayOfMonth() + "日, "
                    + weekdayCn(currentDate);
        } else {
            text = currentDate.getYear() + "年" + currentDate.getMonthValue() + "月"
                    + currentDate.getDayOfMonth() + "日, " + weekdayCn(currentDate);
        }
        selectedDateLabel.setText(text);
        selectedLunarLabel.setText(LunarUtils.getSimplifiedLunarDateString(currentDate));
    }

    private void updateStatus() {
        Event selected = eventList.getSelectedValue();
        if (selected != null) {
            statusLabel.setText("已选择 · " + selected.getTitle());
        } else if (focusSession.getState() == FocusSession.State.RUNNING) {
            statusLabel.setText("专注中 · 剩余 " + formatClock(focusSession.getRemainingSeconds()));
        } else if (focusSession.getState() == FocusSession.State.PAUSED) {
            statusLabel.setText("专注已暂停 · " + formatClock(focusSession.getRemainingSeconds()));
        } else {
            statusLabel.setText("双击日程可编辑，右键查看更多操作");
        }
    }

    private void updateStats() {
        statsLabel.setText("共 " + agendaCount + " 个日程" + (weekMode ? " · 周视图" : ""));
    }

    private void selectToday() {
        currentDate = LocalDate.now();
        monthCalendar.setSelection(currentDate, true);
        monthCalendar.refreshToday();
        lastKnownToday = currentDate;
        refreshAll();
    }

    private void setWeekMode(boolean week) {
        if (weekMode == week) {
            return;
        }
        weekMode = week;
        refreshTimeline();
        updateStats();
    }

    private static String weekdayCn(LocalDate date) {
        return "星期" + "一二三四五六日".charAt(date.getDayOfWeek().getValue() - 1);
    }

    // ------------------------------------------------------------------ 事件操作

    private void addNewEvent(LocalDate date) {
        LocalDate target = date == null ? currentDate : date;
        EventDialog dialog = new EventDialog(this, "添加事件", null, target);
        dialog.setVisible(true);
        Event created = dialog.getEvent();
        if (created == null) {
            return;
        }
        try {
            calendarService.addEvent(created);
            currentDate = created.getStartTime().toLocalDate();
            monthCalendar.setSelection(currentDate, true);
            afterEventsChanged();
        } catch (IllegalArgumentException e) {
            Dialogs.error(this, e.getMessage());
        }
    }

    private void editEvent(Event event) {
        if (event == null) {
            return;
        }
        Event series = resolveSeries(event);
        boolean occurrence = series != event;
        EventDialog dialog = new EventDialog(this,
                occurrence ? "编辑重复事件（整个系列）" : "编辑事件", series);
        dialog.setVisible(true);
        Event updated = dialog.getEvent();
        if (updated == null) {
            return;
        }
        try {
            calendarService.updateEvent(series.getId(), updated);
            afterEventsChanged();
        } catch (IllegalArgumentException e) {
            Dialogs.error(this, e.getMessage());
        }
    }

    private void deleteSelectedEvents() {
        List<Event> selected = eventList.getSelectedValuesList();
        if (selected.isEmpty()) {
            Dialogs.info(this, "删除事件", "请先在日程列表中选择要删除的事件。");
            return;
        }
        Map<String, Event> series = new LinkedHashMap<>();
        boolean includesOccurrence = false;
        for (Event event : selected) {
            Event master = resolveSeries(event);
            if (master != event) {
                includesOccurrence = true;
            }
            series.put(master.getId(), master);
        }
        String message;
        if (series.size() == 1) {
            Event master = series.values().iterator().next();
            message = "确定删除「" + master.getTitle() + "」吗？"
                    + (includesOccurrence || master.getRecurrenceRule() != null
                    ? "\n该重复系列的所有日程都会被删除。" : "");
        } else {
            message = "确定删除选中的 " + series.size() + " 个日程吗？"
                    + (includesOccurrence ? "\n其中包含重复系列，将删除整个系列。" : "");
        }
        if (!Dialogs.confirm(this, "删除日程", message, "删除")) {
            return;
        }
        for (Event master : series.values()) {
            calendarService.deleteEvent(master.getId());
        }
        afterEventsChanged();
    }

    private void showEventDetails() {
        Event selected = eventList.getSelectedValue();
        if (selected == null) {
            Dialogs.info(this, "事件详情", "请先在日程列表中选择一个事件。");
            return;
        }
        StringBuilder details = new StringBuilder();
        details.append(selected.getTitle()).append("\n\n");
        details.append("时间：").append(DateTimeUtils.formatFullDateTime(selected.getStartTime()));
        if (!selected.isAllDay()) {
            details.append(" – ").append(DateTimeUtils.formatTime(selected.getEndTime().toLocalTime()));
        } else {
            details.append("（全天）");
        }
        details.append("\n");
        details.append("农历：").append(LunarUtils.getSimplifiedLunarDateString(
                selected.getStartTime().toLocalDate())).append("\n");
        details.append("时长：").append(formatDuration(selected.getDuration())).append("\n");
        if (selected.getLocation() != null && !selected.getLocation().isEmpty()) {
            details.append("地点：").append(selected.getLocation()).append("\n");
        }
        if (selected.getCategory() != null && !selected.getCategory().isEmpty()) {
            details.append("分类：").append(selected.getCategory()).append("\n");
        }
        Event master = resolveSeries(selected);
        if (master != selected) {
            details.append("重复实例：").append(master.getTitle()).append("\n");
        } else if (selected.getRecurrenceRule() != null && selected.getRecurrenceRule().isRecurring()) {
            details.append("重复：").append(selected.getRecurrenceRule().getFriendlyDescription()).append("\n");
        } else {
            details.append("重复：不重复\n");
        }
        if (selected.getReminders() != null && !selected.getReminders().isEmpty()) {
            details.append("提醒：");
            for (Reminder reminder : selected.getReminders()) {
                details.append("\n  · ").append(reminder.getFriendlyDescription());
            }
        } else {
            details.append("提醒：无");
        }
        if (selected.getDescription() != null && !selected.getDescription().isEmpty()) {
            details.append("\n\n描述：\n").append(selected.getDescription());
        }
        Dialogs.info(this, "事件详情", details.toString());
    }

    private Event resolveSeries(Event event) {
        String id = event.getId();
        if (id == null) {
            return event;
        }
        int index = id.indexOf("_occurrence_");
        if (index > 0) {
            Event master = calendarService.getEventById(id.substring(0, index));
            if (master != null) {
                return master;
            }
        }
        return event;
    }

    private void afterEventsChanged() {
        syncReminders();
        saveEvents();
        refreshAll();
    }

    private static String formatDuration(Duration duration) {
        long days = duration.toDays();
        long hours = duration.toHours() % 24;
        long minutes = duration.toMinutes() % 60;
        StringBuilder text = new StringBuilder();
        if (days > 0) {
            text.append(days).append("天");
        }
        if (hours > 0) {
            text.append(hours).append("小时");
        }
        if (minutes > 0 || text.length() == 0) {
            text.append(minutes).append("分钟");
        }
        return text.toString();
    }

    private void syncReminders() {
        reminderService.setEvents(calendarService.getAllEvents());
    }

    private void loadEvents() {
        try {
            List<Event> events = storageService.loadEvents();
            for (Event event : events) {
                calendarService.addEvent(event);
            }
            syncReminders();
        } catch (Exception e) {
            logger.logError("加载事件失败", e);
            Dialogs.error(this, "加载事件失败：" + e.getMessage());
        }
    }

    private void saveEvents() {
        try {
            storageService.saveEvents(calendarService.getAllEvents());
        } catch (Exception e) {
            logger.logError("保存事件失败", e);
            Dialogs.error(this, "保存事件失败：" + e.getMessage());
        }
    }

    private JPopupMenu createEventPopupMenu() {
        JPopupMenu menu = new JPopupMenu();
        menu.setUI(new javax.swing.plaf.basic.BasicPopupMenuUI());
        menu.setOpaque(true);
        menu.setBackground(Theme.CARD);
        menu.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        menu.add(menuItem("编辑事件", this::editSelectedEvent));
        menu.add(menuItem("删除事件", this::deleteSelectedEvents));
        JPopupMenu.Separator separator = new JPopupMenu.Separator();
        separator.setBackground(Theme.LINE);
        separator.setForeground(Theme.LINE);
        menu.add(separator);
        menu.add(menuItem("查看详情", this::showEventDetails));
        return menu;
    }

    private JMenuItem menuItem(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.setUI(new javax.swing.plaf.basic.BasicMenuItemUI());
        item.setOpaque(true);
        item.setFont(Theme.font(Font.PLAIN, 13));
        item.setBackground(Theme.CARD);
        item.setForeground(Theme.TEXT);
        item.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 24));
        item.addActionListener(e -> action.run());
        return item;
    }

    private void editSelectedEvent() {
        Event selected = eventList.getSelectedValue();
        if (selected == null) {
            Dialogs.info(this, "编辑事件", "请先在日程列表中选择要编辑的事件。");
            return;
        }
        editEvent(selected);
    }

    // ------------------------------------------------------------------ 专注

    private void onFocusStateChanged(FocusSession.State oldState, FocusSession.State newState) {
        refreshFocusWidgets();
        revalidate();
        switch (newState) {
            case RUNNING:
                startFocusTicker();
                if (oldState == FocusSession.State.IDLE || oldState == FocusSession.State.COMPLETED) {
                    logger.logInfo("专注开始: " + focusSession.getMinutes() + " 分钟");
                    statusLabel.setText("专注开始 · " + focusSession.getMinutes() + " 分钟");
                } else {
                    statusLabel.setText("继续专注");
                }
                showFocusView();
                break;
            case PAUSED:
                stopFocusTicker();
                statusLabel.setText("专注已暂停 · " + formatClock(focusSession.getRemainingSeconds()));
                break;
            case COMPLETED:
                stopFocusTicker();
                logger.logInfo("专注完成: " + focusSession.getMinutes() + " 分钟");
                statusLabel.setText("专注完成 · " + focusSession.getMinutes() + " 分钟");
                playCompletionSound();
                SwingUtilities.invokeLater(() -> showCompletionDialog(false));
                break;
            case IDLE:
            default:
                stopFocusTicker();
                showWorkspace();
                if (oldState == FocusSession.State.COMPLETED) {
                    statusLabel.setText("专注完成");
                } else {
                    statusLabel.setText("专注已结束");
                }
                break;
        }
        updateStats();
    }

    private void showFocusView() {
        rightCards.show(rightCardsPanel, "focus");
        focusView.refresh();
    }

    private void showWorkspace() {
        rightCards.show(rightCardsPanel, "work");
        refreshAgenda();
    }

    private void refreshFocusWidgets() {
        focusPanel.refresh();
        focusView.refresh();
        FocusSession.State state = focusSession.getState();
        boolean active = state == FocusSession.State.RUNNING || state == FocusSession.State.PAUSED;
        boolean wasVisible = focusPill.isVisible();
        focusPill.setVisible(active);
        if (active) {
            focusPill.setText((state == FocusSession.State.RUNNING ? "专注中 " : "已暂停 ")
                    + formatClock(focusSession.getRemainingSeconds()));
        }
        if (wasVisible != active) {
            revalidate();
        }
        String title;
        if (state == FocusSession.State.RUNNING) {
            title = "日历 · 专注中 " + formatClock(focusSession.getRemainingSeconds());
        } else if (state == FocusSession.State.PAUSED) {
            title = "日历 · 专注已暂停 " + formatClock(focusSession.getRemainingSeconds());
        } else {
            title = "日历";
        }
        setTitle(title);
    }

    private void startFocusTicker() {
        if (focusTicker == null) {
            focusTicker = new Timer(200, e -> {
                focusSession.tick();
                if (focusSession.getState() == FocusSession.State.RUNNING) {
                    refreshFocusWidgets();
                }
            });
            focusTicker.setCoalesce(true);
        }
        if (!focusTicker.isRunning()) {
            focusTicker.start();
        }
    }

    private void stopFocusTicker() {
        if (focusTicker != null && focusTicker.isRunning()) {
            focusTicker.stop();
        }
    }

    private void showCompletionDialog(boolean whileAway) {
        if (focusSession.getState() != FocusSession.State.COMPLETED || completionDialogOpen) {
            return;
        }
        completionDialogOpen = true;
        FocusDoneDialog dialog = new FocusDoneDialog(this, focusSession.getMinutes(),
                whileAway || focusSession.wasCompletedWhileAway(),
                () -> {
                    completionDialogOpen = false;
                    focusSession.acknowledgeCompletion();
                });
        dialog.showDialog();
        updateStatus();
    }

    private void restoreFocusStatus() {
        FocusSession.State state = focusSession.getState();
        if (state == FocusSession.State.RUNNING) {
            statusLabel.setText("专注已恢复 · 剩余 " + formatClock(focusSession.getRemainingSeconds()));
        } else if (state == FocusSession.State.PAUSED) {
            statusLabel.setText("专注已暂停 · 剩余 " + formatClock(focusSession.getRemainingSeconds()));
        }
        if (state == FocusSession.State.RUNNING || state == FocusSession.State.PAUSED) {
            logger.logInfo("已恢复专注会话，剩余 " + formatClock(focusSession.getRemainingSeconds()));
        }
    }

    private void playCompletionSound() {
        Toolkit.getDefaultToolkit().beep();
        Timer second = new Timer(320, e -> Toolkit.getDefaultToolkit().beep());
        second.setRepeats(false);
        second.start();
    }

    private static String formatClock(int seconds) {
        int safe = Math.max(0, seconds);
        return String.format("%02d:%02d", safe / 60, safe % 60);
    }

    // ------------------------------------------------------------------ 列表

    private static class EventListModel extends AbstractListModel<Event> {
        private List<Event> events = new ArrayList<>();

        void setEvents(List<Event> events) {
            int oldSize = this.events.size();
            this.events = new ArrayList<>(events);
            if (oldSize > 0) {
                fireIntervalRemoved(this, 0, oldSize - 1);
            }
            int newSize = this.events.size();
            if (newSize > 0) {
                fireIntervalAdded(this, 0, newSize - 1);
            }
        }

        @Override
        public int getSize() {
            return events.size();
        }

        @Override
        public Event getElementAt(int index) {
            return events.get(index);
        }
    }

    private static class EventListCellRenderer extends JPanel implements ListCellRenderer<Event> {
        private final JPanel stripe = new JPanel();
        private final JLabel titleLabel = Theme.label("", Font.BOLD, 13, Theme.TEXT);
        private final JLabel metaLabel = Theme.label("", Font.PLAIN, 11, Theme.MUTED);
        private final JLabel badgeLabel = Theme.label("", Font.PLAIN, 10, Theme.DIM);

        EventListCellRenderer() {
            super(new BorderLayout(10, 0));
            setOpaque(true);
            setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
            stripe.setOpaque(true);
            stripe.setPreferredSize(new Dimension(3, 0));
            add(stripe, BorderLayout.WEST);

            JPanel texts = new JPanel();
            texts.setOpaque(false);
            texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
            titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            metaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            texts.add(titleLabel);
            texts.add(Box.createVerticalStrut(4));
            texts.add(metaLabel);
            add(texts, BorderLayout.CENTER);

            badgeLabel.setVerticalAlignment(SwingConstants.TOP);
            add(badgeLabel, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Event> list, Event event,
                int index, boolean isSelected, boolean cellHasFocus) {
            setBackground(isSelected ? new Color(0x3A, 0x3A, 0x3A) : Theme.CARD);
            stripe.setBackground(Theme.eventColor(event.getColor(), event.getTitle()));
            titleLabel.setText(event.getTitle());
            titleLabel.setForeground(Theme.TEXT);

            String time = event.isAllDay() ? "全天"
                    : DateTimeUtils.formatTime(event.getStartTime().toLocalTime()) + " – "
                    + DateTimeUtils.formatTime(event.getEndTime().toLocalTime());
            if (event.getLocation() != null && !event.getLocation().isEmpty()) {
                time += " · " + event.getLocation();
            }
            metaLabel.setText(time);

            StringBuilder badges = new StringBuilder();
            if (event.getReminders() != null && !event.getReminders().isEmpty()) {
                badges.append("提醒");
            }
            if (event.getRecurrenceRule() != null && event.getRecurrenceRule().isRecurring()) {
                if (badges.length() > 0) {
                    badges.append(" · ");
                }
                badges.append("重复");
            }
            badgeLabel.setText(badges.toString());
            return this;
        }
    }
}
