package monopoly.model;

/**
 * Неизменяемый результат двух шестигранных кубиков.
 * @param first значение первого кубика
 * @param second значение второго кубика
 */
public record DiceRoll(int first, int second) {
    /**
     * Проверяет значения кубиков.
     * @param first значение от 1 до 6
     * @param second значение от 1 до 6
     * @throws IllegalArgumentException если значение вне диапазона
     */
    public DiceRoll {
        if (first < 1 || first > 6 || second < 1 || second > 6) {
            throw new IllegalArgumentException("Значение кубика должно быть от 1 до 6");
        }
    }

    /**
     * Складывает значения кубиков.
     * @return сумма от 2 до 12
     */
    public int total() {
        return first + second;
    }

    /**
     * Проверяет равенство значений.
     * @return true для дубля
     */
    public boolean isDouble() {
        return first == second;
    }
}
