package monopoly.model.finance;

import java.util.Objects;
import java.util.Optional;

/**
 * Неоплаченный обязательный платёж. Деньги до урегулирования сохраняются у должника.
 * @param debtorId идентификатор должника
 * @param creditorId идентификатор кредитора, пустой Optional обозначает банк
 * @param amount полная сумма обязательства
 * @param reason причина долга
 */
public record Debt(String debtorId, Optional<String> creditorId, int amount, Reason reason) {
    /**
     * Проверяет описание обязательства.
     * @param debtorId непустой идентификатор должника
     * @param creditorId идентификатор другого игрока или пустой Optional для банка
     * @param amount положительная сумма
     * @param reason причина долга
     * @throws IllegalArgumentException если идентификаторы или сумма недопустимы
     * @throws NullPointerException если Optional или причина отсутствует
     */
    public Debt {
        Objects.requireNonNull(creditorId, "Кредитор должен быть задан через Optional");
        Objects.requireNonNull(reason, "Причина долга обязательна");
        if (debtorId == null || debtorId.isBlank() || amount <= 0
                || creditorId.filter(id -> id.isBlank() || id.equals(debtorId)).isPresent()) {
            throw new IllegalArgumentException("Недопустимые параметры долга");
        }
    }

    /** Причины возникновения обязательного платежа. */
    public enum Reason {
        /** Аренда другому игроку. */
        RENT,
        /** Налог банку. */
        TAX,
        /** Обязательная выплата за освобождение из тюрьмы. */
        JAIL_FINE,
        /** Обязательный платёж по карточке. */
        CARD,
        /** Обязательные проценты за полученную заложенную недвижимость. */
        MORTGAGE_INTEREST
    }
}
