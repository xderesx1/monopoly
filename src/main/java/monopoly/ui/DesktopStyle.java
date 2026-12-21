package monopoly.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;

/** Оформление игрового окна и общих элементов. */
final class DesktopStyle {
    static final Color BG = new Color(0x131313);
    static final Color PANEL = new Color(0x1D1D1D);
    static final Color TILE = new Color(0x292929);
    static final Color BORDER = new Color(0x515151);
    static final Color TEXT = new Color(0xF3F3F3);
    static final Color MUTED = new Color(0xBEBEBE);
    static final Color EMPHASIS = Color.WHITE;
    static final Color DARK_TEXT = new Color(0x171717);

    private DesktopStyle() {
    }

    static void installMonochromeTheme() {
        MetalLookAndFeel.setCurrentTheme(new DefaultMetalTheme() {
            @Override
            protected ColorUIResource getPrimary1() {
                return new ColorUIResource(0x333333);
            }

            @Override
            protected ColorUIResource getPrimary2() {
                return new ColorUIResource(0x888888);
            }

            @Override
            protected ColorUIResource getPrimary3() {
                return new ColorUIResource(0xDEDEDE);
            }
        });
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (UnsupportedLookAndFeelException exception) {
            throw new IllegalStateException("Не удалось применить стандартную тему Swing", exception);
        }
    }

    static JPanel panel(java.awt.LayoutManager layout, Color background) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(background);
        return panel;
    }

    static JLabel label(String text, int size, int weight, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.SANS_SERIF, weight, size));
        label.setForeground(color);
        return label;
    }

    static JButton button(String text, boolean primary) {
        JButton button = new JButton(text);
        button.putClientProperty("html.disable", true);
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        button.setBackground(primary ? EMPHASIS : TILE);
        button.setForeground(primary ? DARK_TEXT : TEXT);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(primary ? EMPHASIS : BORDER),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        return button;
    }

    static JTextArea textArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        area.setBackground(PANEL);
        area.setForeground(MUTED);
        area.setCaretColor(TEXT);
        area.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 6));
        return area;
    }

    static JScrollPane scroll(JComponent content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.getVerticalScrollBar().setUnitIncrement(16);
        pane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        pane.getViewport().setBackground(PANEL);
        return pane;
    }
}
