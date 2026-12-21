package monopoly.ui;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import monopoly.model.board.Cell;

/** Пиктограммы поля в единой сетке 32 × 32. Цвет задаёт клетка. */
final class CellIcons {
    private static final int GRID = 32;

    private CellIcons() {
    }

    static void draw(Graphics2D graphics, Cell cell, int x, int y, int size) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            double scale = size / (double) GRID;
            g.scale(scale, scale);
            g.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (cell.getType()) {
                case GO -> start(g);
                case CHANCE -> chance(g);
                case COMMUNITY_CHEST -> treasury(g);
                case JAIL -> jail(g);
                case GO_TO_JAIL -> transfer(g);
                case FREE_PARKING -> parking(g);
                case TAX -> receipt(g);
                case RAILROAD -> train(g);
                case UTILITY -> {
                    if (cell.getIndex() == 12) {
                        bolt(g);
                    } else {
                        water(g);
                    }
                }
                case STREET -> { }
            }
        } finally {
            g.dispose();
        }
    }

    private static void start(Graphics2D g) {
        g.drawLine(4, 8, 4, 24);
        g.drawLine(8, 16, 27, 16);
        line(g, 19, 8, 27, 16, 19, 24);
    }

    private static void chance(Graphics2D g) {
        Path2D mark = new Path2D.Double();
        mark.moveTo(9, 10);
        mark.curveTo(9, 2, 24, 2, 24, 10);
        mark.curveTo(24, 15, 16, 15, 16, 20);
        g.draw(mark);
        g.fillOval(14, 24, 4, 4);
    }

    private static void treasury(Graphics2D g) {
        g.drawRoundRect(4, 12, 24, 16, 4, 4);
        g.drawArc(6, 5, 20, 14, 0, 180);
        g.drawLine(5, 17, 27, 17);
        g.drawRoundRect(13, 16, 6, 6, 2, 2);
    }

    private static void jail(Graphics2D g) {
        g.drawRoundRect(6, 4, 20, 24, 3, 3);
        g.drawLine(12, 5, 12, 27);
        g.drawLine(20, 5, 20, 27);
        g.drawLine(6, 20, 26, 20);
    }

    private static void transfer(Graphics2D g) {
        g.drawRoundRect(18, 5, 11, 22, 3, 3);
        g.drawLine(23, 6, 23, 26);
        g.drawLine(3, 16, 16, 16);
        line(g, 11, 11, 16, 16, 11, 21);
    }

    private static void parking(Graphics2D g) {
        g.drawRoundRect(4, 4, 24, 24, 5, 5);
        Path2D letter = new Path2D.Double();
        letter.moveTo(12, 23);
        letter.lineTo(12, 9);
        letter.lineTo(17, 9);
        letter.curveTo(23, 9, 23, 17, 17, 17);
        letter.lineTo(12, 17);
        g.draw(letter);
    }

    private static void receipt(Graphics2D g) {
        line(g, 7, 4, 25, 4, 25, 28, 21, 25, 16, 28, 11, 25, 7, 28, 7, 4);
        g.drawLine(11, 10, 21, 10);
        g.drawLine(11, 15, 21, 15);
        g.drawLine(11, 20, 17, 20);
    }

    private static void train(Graphics2D g) {
        g.drawRoundRect(7, 3, 18, 22, 5, 5);
        g.drawRoundRect(10, 7, 12, 7, 2, 2);
        g.fillOval(10, 18, 3, 3);
        g.fillOval(19, 18, 3, 3);
        g.drawLine(10, 25, 7, 29);
        g.drawLine(22, 25, 25, 29);
    }

    private static void bolt(Graphics2D g) {
        line(g, 19, 3, 8, 18, 15, 18, 13, 29, 24, 14, 17, 14, 19, 3);
    }

    private static void water(Graphics2D g) {
        Path2D drop = new Path2D.Double();
        drop.moveTo(16, 3);
        drop.curveTo(13, 9, 7, 14, 7, 20);
        drop.curveTo(7, 31, 25, 31, 25, 20);
        drop.curveTo(25, 14, 19, 9, 16, 3);
        g.draw(drop);
        g.drawArc(11, 16, 11, 8, 180, 90);
    }

    private static void line(Graphics2D g, int... coordinates) {
        Path2D line = new Path2D.Double();
        line.moveTo(coordinates[0], coordinates[1]);
        for (int i = 2; i < coordinates.length; i += 2) {
            line.lineTo(coordinates[i], coordinates[i + 1]);
        }
        g.draw(line);
    }
}
