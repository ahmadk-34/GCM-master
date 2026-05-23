package client;

import common.BotChatResponse;
import common.MessageType;
import common.ServerResponse;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Floating website-style assistant: launcher button + slide-up panel with bubbles.
 */
public class SupportChatWidget {

    private static final String SCREEN = "CHAT_WIDGET";

    private final ClientController controller;
    private final VBox messagesBox = new VBox(8);
    private final ScrollPane scroll = new ScrollPane(messagesBox);
    private final TextField input = new TextField();
    private final Region root;
    private final VBox panel;
    private final Button sendBtn = new Button("Send");

    private boolean expanded;
    private String lastTopic;
    private final StringBuilder transcript = new StringBuilder();
    private boolean waiting;
    private Label typingHint;

    public SupportChatWidget(ClientController controller) {
        this.controller = controller;

        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(280);
        scroll.setMaxHeight(320);
        messagesBox.setPadding(new Insets(8));
        messagesBox.setFillWidth(true);
        messagesBox.getChildren().addListener((ListChangeListener<Node>) c -> scrollToBottom());

        Button launcher = new Button("Help");
        launcher.getStyleClass().add("chat-launcher-btn");
        launcher.setMinSize(52, 52);
        launcher.setMaxSize(52, 52);
        launcher.setOnAction(e -> toggleExpanded());

        panel = buildPanel();
        panel.setVisible(false);
        panel.setManaged(false);
        panel.setMaxWidth(380);
        panel.getStyleClass().add("chat-panel");

        HBox row = new HBox(8, panel, launcher);
        row.setAlignment(Pos.BOTTOM_RIGHT);
        row.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        root = row;

        controller.addListener(SCREEN, MessageType.BOT_CHAT, this::onBotReply);
    }

    public Region getRoot() {
        return root;
    }

    public void collapse() {
        setExpanded(false);
    }

    private VBox buildPanel() {
        Label title = new Label("GCM Assistant");
        title.getStyleClass().add("chat-panel-title");

        Button minBtn = new Button("—");
        minBtn.getStyleClass().add("icon-btn");
        minBtn.setOnAction(e -> setExpanded(false));

        HBox header = new HBox(10, title, new Region(), minBtn);
        HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);

        FlowPane chips = new FlowPane(6, 6);
        chips.getChildren().addAll(
                chip("Subscriptions", "Tell me about subscription vs one-time purchase"),
                chip("Downloads", "I have a problem downloading a map"),
                chip("Pricing", "What are the prices and renewal discount?"),
                chip("Help", "help"));

        input.setPromptText("Type a message…");
        input.setOnAction(e -> sendFromInput());

        sendBtn.getStyleClass().add("primary-btn");
        sendBtn.setOnAction(e -> sendFromInput());

        HBox inputRow = new HBox(8, input, sendBtn);
        HBox.setHgrow(input, Priority.ALWAYS);

        return new VBox(10, header, scroll, chips, inputRow);
    }

    private Button chip(String label, String fills) {
        Button b = new Button(label);
        b.getStyleClass().add("chat-chip-btn");
        b.setOnAction(e -> {
            input.setText(fills);
            sendFromInput();
        });
        return b;
    }

    private void toggleExpanded() {
        setExpanded(!expanded);
    }

    private void setExpanded(boolean on) {
        expanded = on;
        panel.setVisible(on);
        panel.setManaged(on);
        if (on) {
            if (messagesBox.getChildren().isEmpty()) {
                addBotBubble("Hi! I’m your **GCM** assistant. Ask about purchases, maps, downloads, or type **help** for topics.");
            }
            scrollToBottom();
        }
    }

    /**
     * ScrollPane vmax updates after layout; a single immediate setVvalue(1) often runs too early.
     */
    private void scrollToBottom() {
        Platform.runLater(() -> {
            scroll.applyCss();
            scroll.layout();
            scroll.setVvalue(1.0);
            Platform.runLater(() -> {
                scroll.setVvalue(1.0);
            });
        });
    }

    private void removeTypingHint() {
        if (typingHint != null) {
            messagesBox.getChildren().remove(typingHint);
            typingHint = null;
        }
    }

    private void sendFromInput() {
        if (waiting) return;
        String text = input.getText().trim();
        if (text.isEmpty()) return;
        input.clear();
        removeTypingHint();
        addUserBubble(text);
        transcript.append("[Customer]: ").append(text).append('\n');
        waiting = true;
        input.setDisable(true);
        sendBtn.setDisable(true);
        typingHint = addHint("Assistant is typing...");
        controller.requestBotChat(text, lastTopic);
    }

    private void onBotReply(ServerResponse resp) {
        waiting = false;
        input.setDisable(false);
        sendBtn.setDisable(false);
        removeTypingHint();
        if (!resp.isSuccess()) {
            addBotBubble("Sorry, I couldn’t reach the assistant. " + resp.getMessage());
            scrollToBottom();
            return;
        }
        BotChatResponse data = resp.getDataAs();
        if (data == null || data.getReply() == null) {
            addBotBubble("No reply from server.");
            scrollToBottom();
            return;
        }
        lastTopic = data.getTopic();
        String plain = formatBotText(data.getReply());
        addBotBubble(plain);
        if (data.isSuggestHuman()) {
            addHint("Queued for staff — track it under Support → My Requests.");
        }
        transcript.append("[Assistant]: ").append(plain).append('\n');
        scrollToBottom();
    }

    private static String formatBotText(String s) {
        return s == null ? "" : s.replace("**", "");
    }

    private void addUserBubble(String text) {
        Label lab = new Label(text);
        lab.setWrapText(true);
        lab.setMaxWidth(280);
        lab.getStyleClass().add("chat-bubble-user");
        HBox row = new HBox(lab);
        row.setAlignment(Pos.CENTER_RIGHT);
        messagesBox.getChildren().add(row);
    }

    private void addBotBubble(String text) {
        Label lab = new Label(formatBotText(text));
        lab.setWrapText(true);
        lab.setMaxWidth(300);
        lab.getStyleClass().add("chat-bubble-bot");
        HBox row = new HBox(lab);
        row.setAlignment(Pos.CENTER_LEFT);
        messagesBox.getChildren().add(row);
    }

    private Label addHint(String text) {
        Label lab = new Label(formatBotText(text));
        lab.getStyleClass().add("chat-hint");
        lab.setWrapText(true);
        messagesBox.getChildren().add(lab);
        return lab;
    }
}
