package monopoly.model.board;

/** Клетка с фиксированной суммой налога. */
public final class TaxCell extends Cell {
    private final int amount;

    /**
     * Создаёт налоговую клетку.
     * @param index индекс от 0 до 39
     * @param name непустое название
     * @param amount положительная сумма налога
     * @throws IllegalArgumentException если параметры недопустимы
     */
    public TaxCell(int index, String name, int amount) {
        super(index, name, CellType.TAX);
        if (amount <= 0) {
            throw new IllegalArgumentException("Налог должен быть положительным");
        }
        this.amount = amount;
    }

    /**
     * Возвращает сумму налога.
     * @return сумма налога
     */
    public int getAmount() {
        return amount;
    }
}
