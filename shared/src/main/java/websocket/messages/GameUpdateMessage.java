package websocket.messages;

import model.GameData;

public class GameUpdateMessage extends ServerMessage {
    private final GameData game;

    public GameUpdateMessage(GameData gameData) {
        super(ServerMessageType.LOAD_GAME);
        this.game = gameData;
    }

    public GameData getGameData() {
        return game;
    }

    @Override
    public String toString() {
        return "GameUpdateMessage{game=" + game + "}";
    }
}
