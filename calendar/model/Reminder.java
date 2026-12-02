package calendar.model;

import java.io.Serializable;
import java.time.*;
import java.util.*;
/**
 * 提醒类，用于表示日程事件的提醒设置
 */
public class Reminder implements Serializable {
    private static final long serialVersionUID = 1L;
    private Duration beforeDuration; // 事件开始前多长时间提醒
    private boolean enabled; // 是否启用此提醒
    private boolean dismissed; // 是否已忽略（用于临时忽略某个提醒）
    private LocalDateTime lastTriggered; // 上次触发时间
    private LocalDateTime snoozeUntil; // 稍后提醒时间
    // 添加友好描述方法
    public String getFriendlyDescription() {
        if (beforeDuration == null) {
            return "无提醒";
        }
        
        long minutes = beforeDuration.toMinutes();
        if (minutes < 60) {
            return minutes + "分钟前";
        } else if (minutes < 1440) {
            long hours = minutes / 60;
            long remainingMinutes = minutes % 60;
            if (remainingMinutes > 0) {
                return hours + "小时" + remainingMinutes + "分钟前";
            } else {
                return hours + "小时前";
            }
        } else {
            long days = minutes / 1440;
            long remainingHours = (minutes % 1440) / 60;
            if (remainingHours > 0) {
                return days + "天" + remainingHours + "小时前";
            } else {
                return days + "天前";
            }
        }
    }
    public Reminder() {
        this.enabled = true;
        this.dismissed = false;
        this.snoozeUntil = null;
    }

    public Reminder(Duration beforeDuration) {
        this.beforeDuration = beforeDuration;
        this.enabled = true;
        this.dismissed = false;
        this.snoozeUntil = null;
    }

    public Duration getBeforeDuration() {
        return beforeDuration;
    }

    public void setBeforeDuration(Duration beforeDuration) {
        this.beforeDuration = beforeDuration;
    }
    // 添加便捷方法：通过分钟数设置提醒时间
    public void setMinutesBefore(long minutes) {
        this.beforeDuration = Duration.ofMinutes(minutes);
    }
    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        // 启用时重置忽略状态
        if (enabled) {
            this.dismissed = false;
        }
    }

    public boolean isDismissed() {
        return dismissed;
    }

    public void setDismissed(boolean dismissed) {
        this.dismissed = dismissed;
    }

    public LocalDateTime getLastTriggered() {
        return lastTriggered;
    }

    public void setLastTriggered(LocalDateTime lastTriggered) {
        this.lastTriggered = lastTriggered;
    }

    public LocalDateTime getSnoozeUntil() {
        return snoozeUntil;
    }

    public void setSnoozeUntil(LocalDateTime snoozeUntil) {
        this.snoozeUntil = snoozeUntil;
    }

    // 检查是否应该提醒
    public boolean shouldRemind() {
        if (!enabled || dismissed) {
            return false;
        }
        
        // 如果设置了稍后提醒，则检查时间是否已到
        if (snoozeUntil != null) {
            return LocalDateTime.now().isAfter(snoozeUntil);
        }
        
        return true;
    }

    // 设置稍后提醒
    public void snooze(Duration duration) {
        this.snoozeUntil = LocalDateTime.now().plus(duration);
    }

    // 重置提醒状态
    public void reset() {
        this.dismissed = false;
        this.snoozeUntil = null;
    }
}