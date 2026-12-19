package monopoly.model.board;

/** Клетка без стоимости, аренды и налога. */
public final class SpecialCell extends Cell {
    /**
     * Создаёт специальную клетку.
     * @param index индекс от 0 до 39
     * @param name непустое название
     * @param type старт, шанс, казна, тюрьма, отправление в тюрьму или парковка
     * @throws IllegalArgumentException если параметры недопустимы
     * @throws NullPointerException если тип отсутствует
     */
    public SpecialCell(int index, String name, CellType type) {
        super(index, name, type);
        if (type == CellType.STREET || type == CellType.RAILROAD
                || type == CellType.UTILITY || type == CellType.TAX) {
            throw new IllegalArgumentException("Для этого типа нужен специализированный класс");
        }
    }
}
