package monopoly.model.board;

import java.util.List;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.Railroad;
import monopoly.model.property.Street;
import monopoly.model.property.Utility;

/** Классическое поле из 40 клеток в порядке движения от старта. */
public final class Board {
    /** Число клеток классического поля. */
    public static final int SIZE = 40;

    private final List<Cell> cells;

    private Board(List<Cell> cells) {
        this.cells = List.copyOf(cells);
    }

    /**
     * Создаёт отдельное классическое поле с американскими названиями улиц.
     * @return новое поле без владельцев недвижимости
     */
    public static Board createClassic() {
        return new Board(List.of(
                new SpecialCell(0, "GO", CellType.GO),
                new Street(1, "Mediterranean Avenue", 60, ColorGroup.BROWN, List.of(2, 10, 30, 90, 160, 250)),
                new SpecialCell(2, "Community Chest", CellType.COMMUNITY_CHEST),
                new Street(3, "Baltic Avenue", 60, ColorGroup.BROWN, List.of(4, 20, 60, 180, 320, 450)),
                new TaxCell(4, "Income Tax", 200),
                new Railroad(5, "Reading Railroad"),
                new Street(6, "Oriental Avenue", 100, ColorGroup.LIGHT_BLUE, List.of(6, 30, 90, 270, 400, 550)),
                new SpecialCell(7, "Chance", CellType.CHANCE),
                new Street(8, "Vermont Avenue", 100, ColorGroup.LIGHT_BLUE, List.of(6, 30, 90, 270, 400, 550)),
                new Street(9, "Connecticut Avenue", 120, ColorGroup.LIGHT_BLUE, List.of(8, 40, 100, 300, 450, 600)),
                new SpecialCell(10, "Jail / Just Visiting", CellType.JAIL),
                new Street(11, "St. Charles Place", 140, ColorGroup.PINK, List.of(10, 50, 150, 450, 625, 750)),
                new Utility(12, "Electric Company"),
                new Street(13, "States Avenue", 140, ColorGroup.PINK, List.of(10, 50, 150, 450, 625, 750)),
                new Street(14, "Virginia Avenue", 160, ColorGroup.PINK, List.of(12, 60, 180, 500, 700, 900)),
                new Railroad(15, "Pennsylvania Railroad"),
                new Street(16, "St. James Place", 180, ColorGroup.ORANGE, List.of(14, 70, 200, 550, 750, 950)),
                new SpecialCell(17, "Community Chest", CellType.COMMUNITY_CHEST),
                new Street(18, "Tennessee Avenue", 180, ColorGroup.ORANGE, List.of(14, 70, 200, 550, 750, 950)),
                new Street(19, "New York Avenue", 200, ColorGroup.ORANGE, List.of(16, 80, 220, 600, 800, 1000)),
                new SpecialCell(20, "Free Parking", CellType.FREE_PARKING),
                new Street(21, "Kentucky Avenue", 220, ColorGroup.RED, List.of(18, 90, 250, 700, 875, 1050)),
                new SpecialCell(22, "Chance", CellType.CHANCE),
                new Street(23, "Indiana Avenue", 220, ColorGroup.RED, List.of(18, 90, 250, 700, 875, 1050)),
                new Street(24, "Illinois Avenue", 240, ColorGroup.RED, List.of(20, 100, 300, 750, 925, 1100)),
                new Railroad(25, "B. & O. Railroad"),
                new Street(26, "Atlantic Avenue", 260, ColorGroup.YELLOW, List.of(22, 110, 330, 800, 975, 1150)),
                new Street(27, "Ventnor Avenue", 260, ColorGroup.YELLOW, List.of(22, 110, 330, 800, 975, 1150)),
                new Utility(28, "Water Works"),
                new Street(29, "Marvin Gardens", 280, ColorGroup.YELLOW, List.of(24, 120, 360, 850, 1025, 1200)),
                new SpecialCell(30, "Go To Jail", CellType.GO_TO_JAIL),
                new Street(31, "Pacific Avenue", 300, ColorGroup.GREEN, List.of(26, 130, 390, 900, 1100, 1275)),
                new Street(32, "North Carolina Avenue", 300, ColorGroup.GREEN, List.of(26, 130, 390, 900, 1100, 1275)),
                new SpecialCell(33, "Community Chest", CellType.COMMUNITY_CHEST),
                new Street(34, "Pennsylvania Avenue", 320, ColorGroup.GREEN, List.of(28, 150, 450, 1000, 1200, 1400)),
                new Railroad(35, "Short Line"),
                new SpecialCell(36, "Chance", CellType.CHANCE),
                new Street(37, "Park Place", 350, ColorGroup.DARK_BLUE, List.of(35, 175, 500, 1100, 1300, 1500)),
                new TaxCell(38, "Luxury Tax", 100),
                new Street(39, "Boardwalk", 400, ColorGroup.DARK_BLUE, List.of(50, 200, 600, 1400, 1700, 2000))
        ));
    }

    /**
     * Возвращает неизменяемый список клеток в порядке движения.
     * @return неизменяемый список клеток в порядке движения
     */
    public List<Cell> getCells() {
        return cells;
    }

    /**
     * Возвращает клетку по индексу.
     * @param index индекс от 0 до 39
     * @return клетка поля
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public Cell getCell(int index) {
        return cells.get(index);
    }
}
