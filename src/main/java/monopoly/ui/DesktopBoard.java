package monopoly.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.board.Board;
import monopoly.model.board.Cell;
import monopoly.model.board.CellType;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;

import static monopoly.ui.DesktopStyle.*;

/** Квадратный маршрут с увеличенными углами и карточкой выбранной клетки в центре. */
final class DesktopBoard extends JPanel {
    private static final int SIDE_STEPS = Board.SIZE / 4;
    private static final Color PAPER = new Color(0xE2E2E2);
    private static final Color PROPERTY = new Color(0xF9F9F9);
    private static final Color SPECIAL = new Color(0xD4D4D4);
    private static final Color SELECTED = new Color(0x0F0F0F);
    private final CellButton[] tiles = new CellButton[Board.SIZE];
    private final JComponent center;

    DesktopBoard(IntConsumer selectCell, JComponent center) {
        super(null);
        this.center = center;
        setBackground(BG);
        setPreferredSize(new Dimension(690, 690));
        for (int index = 0; index < Board.SIZE; index++) {
            CellButton tile = new CellButton(index);
            int cellIndex = index;
            tile.addActionListener(event -> selectCell.accept(cellIndex));
            tiles[index] = tile;
            add(tile);
        }
        add(center);
    }

    @Override
    public void doLayout() {
        int size = Math.min(getWidth(), getHeight());
        int offsetX = (getWidth() - size) / 2;
        int offsetY = (getHeight() - size) / 2;
        int corner = size * 15 / 100;
        int[] edges = edges(size, corner);
        for (int index = 0; index < Board.SIZE; index++) {
            int side = index / SIDE_STEPS;
            int step = index % SIDE_STEPS;
            int column = switch (side) {
                case 0 -> step;
                case 1 -> SIDE_STEPS;
                case 2 -> SIDE_STEPS - step;
                default -> 0;
            };
            int row = switch (side) {
                case 0 -> 0;
                case 1 -> step;
                case 2 -> SIDE_STEPS;
                default -> SIDE_STEPS - step;
            };
            tiles[index].setBounds(offsetX + edges[column], offsetY + edges[row],
                    edges[column + 1] - edges[column], edges[row + 1] - edges[row]);
        }
        int innerSize = size - 2 * corner;
        center.setBounds(offsetX + corner, offsetY + corner, innerSize, innerSize);
    }

    private int[] edges(int size, int corner) {
        int[] edges = new int[SIDE_STEPS + 2];
        int innerSize = size - 2 * corner;
        for (int i = 0; i < SIDE_STEPS; i++) {
            edges[i + 1] = corner + i * innerSize / (SIDE_STEPS - 1);
        }
        edges[edges.length - 1] = size;
        return edges;
    }

    void show(GameState game, int selected) {
        List<Player> players = game.getPlayers();
        for (Cell cell : game.getBoard().getCells()) {
            int index = cell.getIndex();
            int owner = game.getOwner(index).map(players::indexOf).map(position -> position + 1).orElse(0);
            String detail = detail(game, cell, owner);
            List<Integer> tokens = new ArrayList<>();
            for (int i = 0; i < players.size(); i++) {
                Player player = players.get(i);
                if (player.getPosition() == index && !game.isBankrupt(player.getId())) {
                    tokens.add(i + 1);
                }
            }
            tiles[index].update(cell, detail, tokens, selected == index);
        }
    }

    private String detail(GameState game, Cell cell, int owner) {
        if (!(cell instanceof PropertyCell property)) {
            return "";
        }
        int index = cell.getIndex();
        if (owner == 0) {
            return money(property.getPrice());
        }
        String ownerNumber = "#" + owner;
        if (game.isMortgaged(index)) {
            return ownerNumber + " · зал.";
        }
        if (cell instanceof Street) {
            int level = game.getBuildingLevel(index);
            if (level > 0) {
                return ownerNumber + (level == 5 ? " · отель" : " · " + level + " д.");
            }
        }
        return ownerNumber;
    }

    static String money(int amount) {
        return String.format(Locale.ROOT, "%,d", amount).replace(',', ' ') + " ¤";
    }

    static String groupMark(Street street) {
        return "Г" + (street.getColorGroup().ordinal() + 1);
    }

    static Color paper() {
        return PAPER;
    }

    private static final class CellButton extends JButton {
        private final boolean corner;
        private final String number;
        private Cell cell;
        private String title;
        private String detail;
        private List<Integer> tokens = List.of();
        private boolean selected;

        private CellButton(int index) {
            corner = index % SIDE_STEPS == 0;
            number = String.format(Locale.ROOT, "%02d", index);
            setName("cell-" + index);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        private void update(Cell cell, String detail, List<Integer> tokens, boolean selected) {
            this.cell = cell;
            this.title = switch (cell.getType()) {
                case COMMUNITY_CHEST -> "Казна";
                case GO_TO_JAIL -> "В тюрьму";
                case JAIL -> "Тюрьма";
                case FREE_PARKING -> "Парковка";
                default -> ConsoleText.cellName(cell);
            };
            this.detail = detail;
            this.tokens = tokens;
            this.selected = selected;
            String name = ConsoleText.cell(cell) + (detail.isEmpty() ? "" : " — " + detail)
                    + (tokens.isEmpty() ? "" : " · игроки " + tokens);
            getAccessibleContext().setAccessibleName(name);
            setToolTipText(name);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (cell == null || getWidth() < 12 || getHeight() < 12) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int width = getWidth();
                int height = getHeight();
                Color paper = cell instanceof PropertyCell ? PROPERTY : SPECIAL;
                Color ink = selected ? Color.WHITE : DARK_TEXT;
                g.setColor(selected ? SELECTED : getModel().isRollover() ? PAPER : paper);
                g.fillRect(1, 1, width - 2, height - 2);
                g.setColor(isFocusOwner() ? new Color(0x777777) : DARK_TEXT);
                g.drawRect(0, 0, width - 1, height - 1);
                if (isFocusOwner() || selected) {
                    g.setColor(ink);
                    g.drawRect(2, 2, width - 5, height - 5);
                }

                g.setColor(ink);
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
                g.drawString(number, 5, 14);
                if (cell instanceof Street street) {
                    String group = groupMark(street);
                    int labelWidth = g.getFontMetrics().stringWidth(group);
                    g.drawString(group, width - 5 - labelWidth, 14);
                }
                int tokenSize = Math.min(13, Math.max(9, (width - 10) / Math.max(1, tokens.size()) - 2));
                int tokenColumns = Math.min(Math.max(1, (width - 10) / (tokenSize + 2)), tokens.size());
                int tokenRows = tokenColumns == 0 ? 0 : (tokens.size() + tokenColumns - 1) / tokenColumns;
                int tokenTop = height - 3 - tokenRows * (tokenSize + 1);
                int detailsY = tokenTop - 2;
                int titleWidth = width - 10;
                if (cell.getType() != CellType.STREET) {
                    if (!corner && width > height) {
                        int size = Math.min(28, Math.min(width / 3, tokenTop - 13));
                        if (size >= 14) {
                            int y = Math.min((height - size) / 2, tokenTop - size - 3);
                            CellIcons.draw(g, cell, width - size - 5, y, size);
                            titleWidth -= size + 4;
                        }
                    } else {
                        int bottom = detail.isEmpty() ? tokenTop - 3 : detailsY - 13;
                        int size = Math.min(corner ? 49 : 34, Math.min(width - 12, bottom - 44));
                        if (size >= 14) {
                            CellIcons.draw(g, cell, (width - size) / 2, 44 + (bottom - 44 - size) / 2, size);
                        }
                    }
                }
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, corner ? 13 : 11));
                drawTitle(g, title, titleWidth, tokenTop > 43);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
                if (detailsY >= 47) {
                    g.drawString(fit(detail, g.getFontMetrics(), titleWidth), 5, detailsY);
                }
                drawTokens(g, ink, selected ? SELECTED : paper, tokenSize, tokenColumns, tokenRows);
            } finally {
                g.dispose();
            }
        }

        private void drawTitle(Graphics2D g, String title, int width, boolean secondLineFits) {
            FontMetrics metrics = g.getFontMetrics();
            if (!secondLineFits || metrics.stringWidth(title) <= width) {
                g.drawString(fit(title, metrics, width), 5, 29);
                return;
            }
            int split = title.lastIndexOf(' ');
            while (split > 0 && metrics.stringWidth(title.substring(0, split)) > width) {
                split = title.lastIndexOf(' ', split - 1);
            }
            if (split > 0) {
                g.drawString(title.substring(0, split), 5, 29);
                g.drawString(fit(title.substring(split + 1), metrics, width), 5, 41);
            } else {
                g.drawString(fit(title, metrics, width), 5, 29);
            }
        }

        private void drawTokens(Graphics2D g, Color ink, Color paper, int size, int columns, int rows) {
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, size - 1));
            for (int i = 0; i < tokens.size(); i++) {
                int x = 5 + (i % columns) * (size + 2);
                int y = getHeight() - 3 - (rows - i / columns) * (size + 1);
                g.setColor(ink);
                g.fillOval(x, y, size, size);
                g.setColor(paper);
                String number = tokens.get(i).toString();
                g.drawString(number, x + (size - g.getFontMetrics().stringWidth(number)) / 2, y + size - 2);
            }
        }

        private String fit(String text, FontMetrics metrics, int width) {
            if (metrics.stringWidth(text) <= width) {
                return text;
            }
            int end = text.length();
            while (end > 0 && metrics.stringWidth(text.substring(0, end) + "…") > width) {
                end--;
            }
            return text.substring(0, end) + "…";
        }
    }
}
