package websocket.messages;

import model.GameData;

public class NotificationMessage extends ServerMessage {
    private final String message;
    private final GameData gameData;

    public NotificationMessage(String message, GameData gameData) {
        super(ServerMessageType.NOTIFICATION);
        this.message = message;
        this.gameData = gameData;
    }

    public String getMessage() {
        return message;
    }

    public GameData getGameData() {
        return gameData;
    }

    @Override
    public String toString() {
        return "NotificationMessage{message='" + message + "', gameData=" + gameData + "}";
    }
}
