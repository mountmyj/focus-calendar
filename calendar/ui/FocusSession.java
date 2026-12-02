package calendar.ui;

import calendar.utils.Logger;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 专注会话：基于系统时钟计算剩余时间（休眠/卡顿后不会漂移），支持暂停、恢复与重启续接。
 * 状态与剩余时间写入 focus.properties，退出应用后再次启动可继续上一次专注。
 */
public class FocusSession {
    public enum State { IDLE, RUNNING, PAUSED, COMPLETED }

    public interface Listener {
        void onStateChanged(State oldState, State newState);
    }

    public static final int MIN_MINUTES = 5;
    public static final int MAX_MINUTES = 240;
    public static final int STEP_MINUTES = 5;

    private static final String STATE_FILE = "focus.properties";

    private final List<Listener> listeners = new ArrayList<>();
    private State state = State.IDLE;
    private int minutes = 30;
    private long startedAtMs;
    private long endAtMs;
    private long remainingMs;
    private boolean restoreCompleted;
    private boolean completedWhileAway;

    public FocusSession() {
        load();
    }

    public State getState() {
        return state;
    }

    public boolean isActive() {
        return state == State.RUNNING || state == State.PAUSED;
    }

    public int getMinutes() {
        return minutes;
    }

    public void setMinutes(int value) {
        if (state != State.IDLE) {
            return;
        }
        int clamped = Math.max(MIN_MINUTES, Math.min(MAX_MINUTES, value));
        clamped = Math.round(clamped / (float) STEP_MINUTES) * STEP_MINUTES;
        this.minutes = clamped;
        save();
    }

    public void addListener(Listener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void start() {
        if (state == State.RUNNING || state == State.PAUSED) {
            return;
        }
        long now = System.currentTimeMillis();
        startedAtMs = now;
        endAtMs = now + minutes * 60_000L;
        remainingMs = minutes * 60_000L;
        restoreCompleted = false;
        completedWhileAway = false;
        changeState(State.RUNNING);
        save();
    }

    public void pause() {
        if (state != State.RUNNING) {
            return;
        }
        remainingMs = Math.max(0, endAtMs - System.currentTimeMillis());
        changeState(State.PAUSED);
        save();
    }

    public void resume() {
        if (state != State.PAUSED) {
            return;
        }
        if (remainingMs <= 0) {
            remainingMs = 0;
            changeState(State.COMPLETED);
            save();
            return;
        }
        endAtMs = System.currentTimeMillis() + remainingMs;
        changeState(State.RUNNING);
        save();
    }

    public void stop() {
        if (state == State.IDLE) {
            return;
        }
        startedAtMs = 0;
        endAtMs = 0;
        remainingMs = 0;
        restoreCompleted = false;
        completedWhileAway = false;
        changeState(State.IDLE);
        save();
    }

    /** 由界面定时器驱动；到点后只切换一次状态。 */
    public void tick() {
        if (state == State.RUNNING && System.currentTimeMillis() >= endAtMs) {
            remainingMs = 0;
            changeState(State.COMPLETED);
            save();
        }
    }

    /** 用户关闭“专注完成”提示后调用。 */
    public void acknowledgeCompletion() {
        if (state != State.COMPLETED) {
            return;
        }
        startedAtMs = 0;
        endAtMs = 0;
        remainingMs = 0;
        restoreCompleted = false;
        completedWhileAway = false;
        changeState(State.IDLE);
        save();
    }

    public long getRemainingMillis() {
        switch (state) {
            case RUNNING:
                return Math.max(0, endAtMs - System.currentTimeMillis());
            case PAUSED:
            case COMPLETED:
                return Math.max(0, remainingMs);
            case IDLE:
            default:
                return totalMillis();
        }
    }

    public int getRemainingSeconds() {
        return (int) Math.ceil(getRemainingMillis() / 1000.0);
    }

    public long getTotalMillis() {
        return totalMillis();
    }

    public double getProgress() {
        if (state == State.COMPLETED) {
            return 1.0;
        }
        if (state == State.IDLE) {
            return 0.0;
        }
        long total = totalMillis();
        if (total <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - getRemainingMillis() / (double) total));
    }

    public LocalDateTime getStartDateTime() {
        return startedAtMs > 0 ? toDateTime(startedAtMs) : null;
    }

    public LocalDateTime getProjectedEndDateTime() {
        if (state == State.RUNNING) {
            return toDateTime(endAtMs);
        }
        if (state == State.PAUSED) {
            return toDateTime(System.currentTimeMillis() + remainingMs);
        }
        if (state == State.COMPLETED && endAtMs > 0) {
            return toDateTime(endAtMs);
        }
        return null;
    }

    /** 启动时若上一次专注在应用关闭期间已经到点，返回 true（仅消费一次）。 */
    public boolean consumeRestoredCompletion() {
        if (restoreCompleted) {
            restoreCompleted = false;
            return true;
        }
        return false;
    }

    public boolean wasCompletedWhileAway() {
        return completedWhileAway;
    }

    private long totalMillis() {
        return minutes * 60_000L;
    }

    private static LocalDateTime toDateTime(long epochMillis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }

    private void changeState(State newState) {
        State old = state;
        if (old == newState) {
            return;
        }
        state = newState;
        for (Listener listener : new ArrayList<>(listeners)) {
            listener.onStateChanged(old, newState);
        }
    }

    private void load() {
        File file = new File(STATE_FILE);
        if (!file.isFile()) {
            return;
        }
        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(file)) {
            props.load(in);
        } catch (IOException e) {
            Logger.getInstance().logError("读取专注状态失败", e);
            return;
        }

        minutes = clampMinutes(parseInt(props.getProperty("minutes"), 30));
        startedAtMs = parseLong(props.getProperty("startedAt"), 0);
        endAtMs = parseLong(props.getProperty("endAt"), 0);
        remainingMs = parseLong(props.getProperty("remainingMs"), 0);

        State loaded;
        try {
            loaded = State.valueOf(props.getProperty("state", "IDLE"));
        } catch (IllegalArgumentException e) {
            loaded = State.IDLE;
        }

        long now = System.currentTimeMillis();
        switch (loaded) {
            case RUNNING:
                if (endAtMs > now) {
                    state = State.RUNNING;
                    remainingMs = endAtMs - now;
                } else {
                    state = State.COMPLETED;
                    remainingMs = 0;
                    restoreCompleted = true;
                    completedWhileAway = true;
                }
                break;
            case PAUSED:
                if (remainingMs > 0) {
                    state = State.PAUSED;
                } else {
                    state = State.COMPLETED;
                    restoreCompleted = true;
                    completedWhileAway = true;
                }
                break;
            case COMPLETED:
                state = State.COMPLETED;
                remainingMs = 0;
                restoreCompleted = true;
                completedWhileAway = true;
                break;
            case IDLE:
            default:
                state = State.IDLE;
                remainingMs = 0;
                break;
        }
    }

    private void save() {
        Properties props = new Properties();
        props.setProperty("state", state.name());
        props.setProperty("minutes", String.valueOf(minutes));
        props.setProperty("startedAt", String.valueOf(startedAtMs));
        props.setProperty("endAt", String.valueOf(endAtMs));
        props.setProperty("remainingMs", String.valueOf(remainingMs));
        try (FileOutputStream out = new FileOutputStream(STATE_FILE)) {
            props.store(out, "calendar focus session");
        } catch (IOException e) {
            Logger.getInstance().logError("保存专注状态失败", e);
        }
    }

    private static int clampMinutes(int value) {
        return Math.max(MIN_MINUTES, Math.min(MAX_MINUTES, value));
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return fallback;
        }
    }
}
