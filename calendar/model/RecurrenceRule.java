package calendar.model;

import java.io.Serializable;
import java.time.*;
import java.time.temporal.*;

/**
 * 重复规则类，用于表示日程事件的重复设置
 */
public class RecurrenceRule implements Serializable {
    private static final long serialVersionUID = 1L;
    public enum Frequency { DAILY, WEEKLY, MONTHLY, YEARLY, NONE }
    
    private Frequency frequency; // 重复频率
    private int interval; // 重复间隔
    private int totalOccurrences; // 总重复次数，-1表示无限
    private LocalDateTime endTime; // 结束时间，null表示无限
    private boolean[] daysOfWeek; // 每周哪几天重复（适用于周重复）
    private int anchorDayOfMonth = -1; // 月重复锚定的日期，避免 31 日经过短月后漂移

    public RecurrenceRule() {
        this.frequency = Frequency.NONE;
        this.interval = 1;
        this.totalOccurrences = -1;
        this.daysOfWeek = new boolean[7]; // 默认都不选
    }

    public Frequency getFrequency() {
        return frequency;
    }

    public void setFrequency(Frequency frequency) {
        this.frequency = frequency;
        this.anchorDayOfMonth = -1;
    }

    public int getInterval() {
        return interval;
    }

    public void setInterval(int interval) {
        if (interval > 0) {
            this.interval = interval;
        }
    }

    public int getTotalOccurrences() {
        return totalOccurrences;
    }

    public void setTotalOccurrences(int totalOccurrences) {
        this.totalOccurrences = totalOccurrences;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public boolean[] getDaysOfWeek() {
        return daysOfWeek;
    }

    public void setDaysOfWeek(boolean[] daysOfWeek) {
        this.daysOfWeek = daysOfWeek;
    }

    public boolean isRecurring() {
        return frequency != Frequency.NONE;
    }

    public boolean isLimitedByOccurrences() {
        return totalOccurrences > 0;
    }

    public boolean isLimitedByTime() {
        return endTime != null;
    }

    // 计算下一个重复事件的时间
    public LocalDateTime getNextOccurrence(LocalDateTime currentOccurrence, int occurrenceCount) {
        if (!isRecurring()) {
            return null;
        }
        
        // 检查是否达到重复限制
        // occurrenceCount 是包括原始事件在内的总次数；无限重复由调用方按查询范围截止
        if (totalOccurrences > 0 && occurrenceCount >= totalOccurrences) {
            return null;
        }
        
        LocalDateTime nextOccurrence = null;
        if (frequency == Frequency.MONTHLY && anchorDayOfMonth < 0) {
            anchorDayOfMonth = currentOccurrence.getDayOfMonth();
        }
        
        // 根据不同的频率计算下一次事件时间
        switch (frequency) {
            case DAILY:
                // 对于DAILY频率，interval表示重复间隔（天）
                // 例如，interval=1表示每天重复，interval=2表示每两天重复
                nextOccurrence = currentOccurrence.plusDays(interval);
                break;
            case WEEKLY:
                nextOccurrence = calculateNextWeeklyOccurrence(currentOccurrence);
                break;
            case MONTHLY:
                nextOccurrence = calculateNextMonthlyOccurrence(currentOccurrence);
                break;
            case YEARLY:
                nextOccurrence = calculateNextYearlyOccurrence(currentOccurrence);
                break;
            default:
                return null;
        }
        
        // 检查是否超过结束时间
        if (endTime != null && nextOccurrence.isAfter(endTime)) {
            return null;
        }
        
        return nextOccurrence;
    }

    // 计算下一个周重复事件的时间
    private LocalDateTime calculateNextWeeklyOccurrence(LocalDateTime currentOccurrence) {
        LocalDateTime next = currentOccurrence.plusWeeks(interval);
        
        // 如果没有指定星期几，则默认按同一星期几重复
        boolean anyDaySelected = false;
        for (boolean day : daysOfWeek) {
            if (day) {
                anyDaySelected = true;
                break;
            }
        }
        
        if (!anyDaySelected) {
            return next;
        }
        
        // 找到下一个匹配的星期几
        for (int i = 0; i < 7; i++) {
            int dayOfWeekIndex = next.getDayOfWeek().getValue() % 7;
            if (daysOfWeek[dayOfWeekIndex]) {
                return next;
            }
            next = next.plusDays(1);
        }
        
        return next;
    }

    // 计算下一个月重复事件的时间
    private LocalDateTime calculateNextMonthlyOccurrence(LocalDateTime currentOccurrence) {
        LocalDateTime next = currentOccurrence.plusMonths(interval);
        int anchor = anchorDayOfMonth > 0 ? anchorDayOfMonth : currentOccurrence.getDayOfMonth();
        if (next.getDayOfMonth() != anchor) {
            next = next.withDayOfMonth(Math.min(anchor, next.toLocalDate().lengthOfMonth()));
        }
        return next;
    }

    // 计算下一个年重复事件的时间
    private LocalDateTime calculateNextYearlyOccurrence(LocalDateTime currentOccurrence) {
        // 简单实现：按相同月日重复
        return currentOccurrence.plusYears(interval);
    }
    
    // 新增方法：获取重复规则的友好描述
    public String getFriendlyDescription() {
        if (!isRecurring()) {
            return "不重复";
        }
        
        StringBuilder description = new StringBuilder();
        
        // 频率描述
        switch (frequency) {
            case DAILY:
                description.append(interval == 1 ? "每天" : "每" + interval + "天");
                break;
            case WEEKLY:
                description.append(interval == 1 ? "每周" : "每" + interval + "周");
                // 周重复时显示具体星期几
                boolean anyDaySelected = false;
                String[] weekDays = {"日", "一", "二", "三", "四", "五", "六"};
                description.append(" (");
                for (int i = 0; i < daysOfWeek.length; i++) {
                    if (daysOfWeek[i]) {
                        if (anyDaySelected) {
                            description.append(",");
                        }
                        description.append("周").append(weekDays[i]);
                        anyDaySelected = true;
                    }
                }
                if (!anyDaySelected) {
                    description.append("不重复");
                }
                description.append(")");
                break;
            case MONTHLY:
                description.append(interval == 1 ? "每月" : "每" + interval + "月");
                break;
            case YEARLY:
                description.append(interval == 1 ? "每年" : "每" + interval + "年");
                break;
            default:
                description.append("不重复");
        }
        
        // 重复限制描述
        if (isLimitedByOccurrences()) {
            description.append("，共").append(totalOccurrences).append("次");
        } else if (isLimitedByTime()) {
            description.append("，直到").append(endTime.toLocalDate().toString());
        } else {
            description.append("，无限重复");
        }
        
        return description.toString();
    }
}