package client;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;

/**
 * Reuses one floating chat widget across navigations so conversation history stays visible.
 * Each screen gets its own {@link StackPane} wrapper so reparenting never strips nodes from
 * scenes kept in {@link Navigator}'s history (otherwise Back would show an empty view).
 */
public class ChatOverlayManager {

    static final Object USERDATA_CHAT_HOST = "GCM_CHAT_STACK_HOST";

    private final ClientController controller;
    private final SupportChatWidget widget;

    public ChatOverlayManager(ClientController controller) {
        this.controller = controller;
        this.widget = new SupportChatWidget(controller);
    }

    public Parent wrap(Parent content) {
        if (!controller.isCustomer()) {
            return content;
        }
        StackPane stack = new StackPane();
        stack.setUserData(USERDATA_CHAT_HOST);
        var w = widget.getRoot();
        StackPane.setAlignment(w, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(w, new Insets(0, 16, 16, 16));
        stack.getChildren().addAll(content, w);
        widget.collapse();
        return stack;
    }

    /**
     * After {@link Navigator#back()}, the shared chat node may still be attached to the forward
     * screen's stack; reattach it to the restored scene's host.
     */
    public void ensureChatOnCurrentScene(Scene scene) {
        if (!controller.isCustomer() || scene == null) {
            return;
        }
        StackPane host = findChatHost(scene.getRoot());
        if (host == null) {
            return;
        }
        var w = widget.getRoot();
        if (!host.getChildren().contains(w)) {
            host.getChildren().add(w);
            StackPane.setAlignment(w, Pos.BOTTOM_RIGHT);
            StackPane.setMargin(w, new Insets(0, 16, 16, 16));
        }
    }

    private static StackPane findChatHost(Node node) {
        if (node instanceof StackPane sp && USERDATA_CHAT_HOST.equals(sp.getUserData())) {
            return sp;
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                StackPane found = findChatHost(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
