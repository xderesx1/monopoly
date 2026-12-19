package monopoly.model.board;

import java.util.Objects;

/** Клетка игрового поля с постоянными индексом, названием и типом. */
public abstract class Cell {
    private final int index;
    private final String name;
    private final CellType type;

    /**
     * Создаёт клетку.
     * @param index индекс от 0 до 39
     * @param name непустое название
     * @param type тип клетки
     * @throws IllegalArgumentException если индекс или название недопустимы
     * @throws NullPointerException если тип отсутствует
     */
    protected Cell(int index, String name, CellType type) {
        if (index < 0 || index >= Board.SIZE) {
            throw new IllegalArgumentException("Индекс клетки должен быть от 0 до 39");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Название клетки должно быть непустым");
        }
        this.index = index;
        this.name = name;
        this.type = Objects.requireNonNull(type, "Тип клетки обязателен");
    }

    /**
     * Возвращает индекс клетки.
     * @return индекс клетки
     */
    public int getIndex() {
        return index;
    }

    /**
     * Возвращает название клетки.
     * @return название клетки
     */
    public String getName() {
        return name;
    }

    /**
     * Возвращает тип клетки.
     * @return тип клетки
     */
    public CellType getType() {
        return type;
    }
}
