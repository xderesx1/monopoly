package monopoly.state;

/** Требует решения о свободной недвижимости до завершения хода или дополнительного броска. */
public final class AwaitingPurchaseState implements PropertyManagementState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.AWAITING_PURCHASE;
    }

    @Override
    public void buyProperty(TurnContext context) {
        context.buyProperty();
    }

    @Override
    public void declinePurchase(TurnContext context) {
        context.declinePurchase();
    }
}
