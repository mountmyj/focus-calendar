package calendar.service;
import calendar.model.RecurrenceRule;
import calendar.model.Event;
import calendar.model.Reminder;
import calendar.utils.Logger;
import calendar.utils.DateTimeUtils;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import calendar.ui.ReminderNotification;

public class ReminderService {
    private static volatile ReminderService instance;
    private ScheduledExecutorService scheduler;
    private boolean isRunning;
    private List<Event> events;
    private Set<String> triggeredReminders; // 用于记录已触发的提醒
    private Logger logger;

    private ReminderService() {
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.isRunning = false;
        this.events = new ArrayList<>();
        this.triggeredReminders = new HashSet<>();
        this.logger = Logger.getInstance();
        loadTriggeredReminders();
        logger.logInfo("ReminderService实例已创建");
    }

    public static ReminderService getInstance() {
        if (instance == null) {
            synchronized (ReminderService.class) {
                if (instance == null) {
                    instance = new ReminderService();
                }
            }
        }
        return instance;
    }
    
    // 设置事件列表
    public void setEvents(List<Event> events) {
        this.events = new ArrayList<>(events);
        logger.logInfo("设置了 " + events.size() + " 个事件用于提醒检查");
    }
    
    // 启动提醒服务
    public void start() {
        if (!isRunning) {
            startReminderChecker();
            logger.logInfo("提醒服务已启动");
        }
    }
    
    // 停止提醒服务
    public void stop() {
        if (isRunning) {
            isRunning = false;
            scheduler.shutdown();
            saveTriggeredReminders();
            logger.logInfo("提醒服务已停止");
        }
    }

    // 启动提醒检查器
    public void startReminderChecker() {
        if (isRunning) {
            return;
        }

        isRunning = true;
        logger.logInfo("提醒检查器已启动，每秒钟检查一次");
        
        scheduler.scheduleAtFixedRate(() -> {
            checkReminders();
        }, 0, 1, TimeUnit.SECONDS); // 每秒钟检查一次
    }

    // 检查所有事件的提醒
    private void checkReminders() {
        try {
            LocalDateTime now = LocalDateTime.now();
            
            for (Event event : events) {
                checkEventReminders(event, now);
                
                // 检查重复事件的提醒
                if (event.getRecurrenceRule() != null) {
                    checkRecurringEventReminders(event, now);
                }
            }
        } catch (Exception e) {
            logger.logError("检查提醒时出错", e);
        }
    }

    // 检查单个事件的提醒
    private void checkEventReminders(Event event, LocalDateTime now) {
        for (Reminder reminder : event.getReminders()) {
            // shouldRemind 会检查启用/忽略/稍后提醒时间（原实现不检查 snoozeUntil，稍后提醒永不生效）
            if (!reminder.isEnabled() || !reminder.shouldRemind()) {
                continue;
            }

            // 计算提醒时间；稍后提醒后以 snoozeUntil 作为本次实际触发时间
            LocalDateTime reminderTime = event.getStartTime().minus(reminder.getBeforeDuration());
            LocalDateTime triggerTime = reminder.getSnoozeUntil() != null
                    ? reminder.getSnoozeUntil() : reminderTime;

            // 检查是否达到提醒时间
            if (triggerTime.isBefore(now) && triggerTime.isAfter(now.minusMinutes(1))) {
                // 提醒 ID 含稍后提醒周期：snooze 后 snoozeUntil 变化 → 新 ID → 到点可再次触发
                String reminderId = event.getId() + "_" + reminderTime.format(DateTimeUtils.DATE_TIME_FORMATTER)
                        + "_" + reminder.getSnoozeUntil();
                
                // 检查是否已经触发过
                if (!triggeredReminders.contains(reminderId)) {
                    showReminderNotification(event, reminder);
                    triggeredReminders.add(reminderId);
                    saveTriggeredReminders();
                }
            }
        }
    }

    // 检查重复事件的提醒
    private void checkRecurringEventReminders(Event event, LocalDateTime now) {
        RecurrenceRule rule = event.getRecurrenceRule();
        LocalDateTime currentOccurrence = event.getStartTime();
        int occurrenceCount = 0;
        
        while (currentOccurrence.isBefore(now.plus(event.getDuration()))) {
            occurrenceCount++;
            currentOccurrence = rule.getNextOccurrence(currentOccurrence, occurrenceCount);
            
            if (currentOccurrence == null) {
                break;
            }
            
            // 检查这个实例的提醒
            for (Reminder reminder : event.getReminders()) {
                if (!reminder.isEnabled()) {
                    continue;
                }

                LocalDateTime reminderTime = currentOccurrence.minus(reminder.getBeforeDuration());
                LocalDateTime triggerTime = reminder.getSnoozeUntil() != null
                        ? reminder.getSnoozeUntil() : reminderTime;

                if (triggerTime.isBefore(now) && triggerTime.isAfter(now.minusMinutes(1))) {
                    if (!reminder.isEnabled() || !reminder.shouldRemind()) {
                        continue;
                    }
                    String reminderId = event.getId() + "_occurrence_" + occurrenceCount + "_"
                            + reminderTime.format(DateTimeUtils.DATE_TIME_FORMATTER)
                            + "_" + reminder.getSnoozeUntil();
                    
                    if (!triggeredReminders.contains(reminderId)) {
                        showReminderNotification(event, reminder);
                        triggeredReminders.add(reminderId);
                        saveTriggeredReminders();
                    }
                }
            }
        }
    }

    // 显示提醒通知
    private void showReminderNotification(Event event, Reminder reminder) {
        try {
            // 创建并显示提醒对话框
            SwingUtilities.invokeLater(() -> {
                // 修改构造函数调用，添加正确的参数
                ReminderNotification notification = new ReminderNotification(null, event, reminder);
                notification.setOnStateChanged(
                        () -> StorageService.getInstance().saveEvents(events));
                notification.setVisible(true);
            });
        } catch (Exception e) {
            logger.logError("显示提醒通知失败", e);
        }
    }

    // 保存已触发的提醒
    private void saveTriggeredReminders() {
        StorageService.getInstance().saveTriggeredReminders(triggeredReminders);
    }

    // 加载已触发的提醒
    private void loadTriggeredReminders() {
        this.triggeredReminders = StorageService.getInstance().loadTriggeredReminders();
    }

    // 获取即将到来的提醒
    public List<Map<String, Object>> getUpcomingReminders(int hoursAhead) {
        List<Map<String, Object>> upcomingReminders = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoffTime = now.plusHours(hoursAhead);
        
        for (Event event : events) {
            for (Reminder reminder : event.getReminders()) {
                if (!reminder.isEnabled()) {
                    continue;
                }

                LocalDateTime reminderTime = event.getStartTime().minus(reminder.getBeforeDuration());
                
                if (reminderTime.isAfter(now) && reminderTime.isBefore(cutoffTime)) {
                    Map<String, Object> reminderInfo = new HashMap<>();
                    reminderInfo.put("event", event);
                    reminderInfo.put("reminder", reminder);
                    reminderInfo.put("reminderTime", reminderTime);
                    upcomingReminders.add(reminderInfo);
                }
            }
        }
        
        // 排序：按照提醒时间从小到大
        upcomingReminders.sort(Comparator.comparing(map -> (LocalDateTime) map.get("reminderTime")));
        
        return upcomingReminders;
    }
}