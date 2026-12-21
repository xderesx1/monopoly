package monopoly.ui;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Запускает графическую версию локальной игры. */
public final class DesktopUi {
    /** Открывает окно Swing в потоке событий. */
    public void run() {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("Для графического режима нужен сеанс с доступным экраном.");
            return;
        }
        SwingUtilities.invokeLater(() -> {
            DesktopStyle.installMonochromeTheme();
            JFrame window = new JFrame("Монополия · локальная партия");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setContentPane(new DesktopGamePanel());
            window.setMinimumSize(new Dimension(1090, 760));
            window.pack();
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
