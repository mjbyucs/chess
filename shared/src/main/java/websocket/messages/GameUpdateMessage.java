package websocket.messages;

import model.GameData;

public class GameUpdateMessage extends ServerMessage {
    private final GameData gameData;

    public GameUpdateMessage(GameData gameData) {
        super(ServerMessageType.LOAD_GAME);
        this.gameData = gameData;
    }

    public GameData getGameData() {
        return gameData;
    }
}
