package calendar;

import calendar.model.Event;
import calendar.service.CalendarService;
import calendar.service.ReminderService;
import calendar.service.StorageService;
import calendar.ui.MainFrame;
import calendar.utils.Logger;
import java.util.List;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.*;

/**
 * 日历应用主类
 */
public class Main {
    private static final Logger logger = Logger.getInstance();
    
    public static void main(String[] args) {
        // 设置全局外观
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            logger.logError("无法设置系统外观", e);
        }
        
        // 在Swing EDT线程中启动应用
        SwingUtilities.invokeLater(() -> {
            try {
                logger.logInfo("正在启动日历应用...");
                
                // 创建并显示主窗口
                MainFrame mainFrame = new MainFrame();
                mainFrame.setVisible(true);
                
                // 启动提醒服务
                ReminderService reminderService = ReminderService.getInstance();
                reminderService.start();
                
                // 窗口关闭监听
                mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                mainFrame.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosing(WindowEvent e) {
                        reminderService.stop();
                        CalendarService calendarService = CalendarService.getInstance();
                        StorageService storageService = StorageService.getInstance();
                        storageService.saveEvents(calendarService.getAllEvents());
                        logger.logInfo("日历应用已关闭");
                        logger.close(); // Logger 的 PrintWriter 原来永不关闭，关窗时 flush+close
                    }         
                });
                
                logger.logInfo("日历应用启动成功");
            } catch (Exception e) {
                logger.logError("应用启动失败", e);
                JOptionPane.showMessageDialog(null, "应用启动失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }
}