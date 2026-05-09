package client;

import common.City;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;

/**
 * Shared grey “draft / not yet approved” styling for staff-facing lists.
 */
public final class DraftUi {

    private DraftUi() {}

    /** Grey card when the city is not approved (catalog only lists approved cities; staff lists include drafts). */
    public static void styleCityCardIfDraft(javafx.scene.layout.VBox card, City c) {
        if (c != null && !c.isApproved()) {
            card.getStyleClass().add("city-card-draft");
        }
    }

    public static ListCell<City> newCityListCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(City c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) {
                    setText(null);
                    setStyle(null);
                    return;
                }
                setText(c.getName() + (!c.isApproved() ? " (draft)" : ""));
                if (!c.isApproved()) {
                    setStyle("-fx-text-fill: #64748b;");
                } else {
                    setStyle(null);
                }
            }
        };
    }

    public static void applyCityComboDraftAware(ComboBox<City> box) {
        box.setCellFactory(lv -> newCityListCell());
        box.setButtonCell(newCityListCell());
    }
}
