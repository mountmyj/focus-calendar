package calendar.ui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

/**
 * 深色模态提示框，替代系统外观的 JOptionPane。
 */
public final class Dialogs {
    private Dialogs() {
    }

    public static void error(Component parent, String message) {
        show(parent, "出错了", message, null, null, false);
    }

    public static void info(Component parent, String title, String message) {
        show(parent, title, message, null, null, false);
    }

    public static boolean confirm(Component parent, String title, String message, String okText) {
        return show(parent, title, message, "取消", okText, true);
    }

    private static boolean show(Component parent, String title, String message,
            String cancelText, String okText, boolean withCancel) {
        Window owner = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog;
        if (owner instanceof Frame) {
            dialog = new JDialog((Frame) owner, title, true);
        } else if (owner instanceof Dialog) {
            dialog = new JDialog((Dialog) owner, title, true);
        } else {
            dialog = new JDialog((Frame) null, title, true);
        }
        dialog.setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WINDOW);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(0, 16), Theme.CARD,
                Theme.LINE, 10);
        card.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JTextArea text = new JTextArea(message);
        text.setEditable(false);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setFont(Theme.font(Font.PLAIN, 13));
        text.setForeground(Theme.MUTED);
        text.setColumns(26);
        text.setRows(Math.max(1, message.split("\n", -1).length));
        text.setBorder(null);
        card.add(text, BorderLayout.CENTER);

        final boolean[] accepted = {false};
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);

        if (withCancel) {
            FlatButton cancel = new FlatButton(cancelText == null ? "取消" : cancelText);
            cancel.setStyle(FlatButton.Style.GHOST);
            cancel.setPreferredSize(new Dimension(72, 34));
            cancel.addActionListener(e -> dialog.dispose());
            buttons.add(cancel);
        }

        FlatButton ok = new FlatButton(okText == null ? "确定" : okText);
        ok.setStyle(withCancel ? FlatButton.Style.ACCENT : FlatButton.Style.DARK);
        ok.setPreferredSize(new Dimension(withCancel ? 86 : 76, 34));
        ok.addActionListener(e -> {
            accepted[0] = true;
            dialog.dispose();
        });
        buttons.add(ok);
        card.add(buttons, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close-dialog");
        dialog.getRootPane().getActionMap().put("close-dialog", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });

        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        return accepted[0];
    }
}
