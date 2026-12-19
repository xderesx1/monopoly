package monopoly.state;

import monopoly.model.property.ColorGroup;

/** Общие разрешения управления своим имуществом в устойчивых фазах хода. */
public interface PropertyManagementState extends TurnState {
    @Override
    default void build(TurnContext context, int index) {
        context.build(index);
    }

    @Override
    default void sellBuilding(TurnContext context, int index) {
        context.sellBuilding(index);
    }

    @Override
    default void sellAllBuildings(TurnContext context, ColorGroup color) {
        context.sellAllBuildings(color);
    }

    @Override
    default void mortgage(TurnContext context, int index) {
        context.mortgage(index);
    }

    @Override
    default void redeemMortgage(TurnContext context, int index) {
        context.redeemMortgage(index);
    }
}
