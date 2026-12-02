package calendar.utils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.*;

/**
 * 日志工具类
 */
public class Logger {
    private static volatile Logger instance;
    private PrintWriter writer;
    private DateTimeFormatter formatter;

    private Logger() {
        try {
            // 创建日志文件
            File logFile = new File("calendar.log");
            writer = new PrintWriter(new OutputStreamWriter(
                    new FileOutputStream(logFile, true), StandardCharsets.UTF_8));
            formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static Logger getInstance() {
        if (instance == null) {
            synchronized (Logger.class) {
                if (instance == null) {
                    instance = new Logger();
                }
            }
        }
        return instance;
    }

    // 记录信息日志
    public void logInfo(String message) {
        String logMessage = formatLogMessage("INFO", message);
        System.out.println(logMessage);
        writeToFile(logMessage);
    }

    // 记录错误日志
    public void logError(String message, Exception e) {
        String logMessage = formatLogMessage("ERROR", message);
        System.err.println(logMessage);
        e.printStackTrace(System.err);
        writeToFile(logMessage);
        writeExceptionToFile(e);
    }

    // 格式化日志消息
    private String formatLogMessage(String level, String message) {
        String timestamp = LocalDateTime.now().format(formatter);
        return String.format("[%s] [%s] %s", timestamp, level, message);
    }

    // 写入日志文件
    private void writeToFile(String message) {
        if (writer != null) {
            writer.println(message);
            writer.flush();
        }
    }

    // 写入异常信息到日志文件
    private void writeExceptionToFile(Exception e) {
        if (writer != null) {
            e.printStackTrace(writer);
            writer.flush();
        }
    }

    // 关闭日志文件
    public void close() {
        if (writer != null) {
            writer.close();
        }
    }
}