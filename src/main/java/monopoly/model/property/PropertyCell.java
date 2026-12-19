package monopoly.model.property;

import java.util.List;
import monopoly.model.board.Cell;
import monopoly.model.board.CellType;

/** Постоянные параметры недвижимости. Владение хранится в GameState. */
public abstract class PropertyCell extends Cell {
    private final int price;
    private final int mortgageValue;
    private final List<Integer> rentRates;

    /**
     * Создаёт недвижимость без владельца.
     * @param index индекс клетки
     * @param name непустое название
     * @param type вид недвижимости
     * @param price положительная стоимость
     * @param rentRates непустая таблица положительных тарифов или множителей
     * @throws IllegalArgumentException если параметры недопустимы
     */
    protected PropertyCell(int index, String name, CellType type, int price, List<Integer> rentRates) {
        super(index, name, type);
        if (price <= 0) {
            throw new IllegalArgumentException("Стоимость должна быть положительной");
        }
        if (type != CellType.STREET && type != CellType.RAILROAD && type != CellType.UTILITY) {
            throw new IllegalArgumentException("Нужен тип покупаемой недвижимости");
        }
        if (rentRates == null || rentRates.isEmpty()
                || rentRates.stream().anyMatch(rate -> rate == null || rate <= 0)) {
            throw new IllegalArgumentException("Тарифы должны быть положительными");
        }
        this.price = price;
        this.mortgageValue = price / 2;
        this.rentRates = List.copyOf(rentRates);
    }

    /**
     * Возвращает стоимость покупки.
     * @return стоимость покупки
     */
    public int getPrice() {
        return price;
    }

    /**
     * Возвращает залоговую стоимость, половину цены с округлением вниз.
     * @return залоговая стоимость, половина цены с округлением вниз
     */
    public int getMortgageValue() {
        return mortgageValue;
    }

    /**
     * Возвращает неизменяемые тарифы, смысл индексов определяет вид недвижимости.
     * @return неизменяемые тарифы, смысл индексов определяет вид недвижимости
     */
    public List<Integer> getRentRates() {
        return rentRates;
    }

    /**
     * Вычисляет стоимость выкупа залога с 10% процентов, округлённых вверх.
     * @return залоговая стоимость плюс (залоговая стоимость + 9) / 10
     */
    public int getRedemptionCost() {
        return mortgageValue + getMortgageInterest();
    }

    /**
     * Вычисляет 10% залоговой стоимости с округлением вверх.
     * @return целочисленная сумма процентов
     */
    public int getMortgageInterest() {
        return (mortgageValue + 9) / 10;
    }
}
