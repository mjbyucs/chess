package websocket.messages;

import chess.ChessGame;

public class GameUpdateMessage extends ServerMessage {
    private final ChessGame game;

    public GameUpdateMessage(ChessGame chessGame) {
        super(ServerMessageType.LOAD_GAME);
        this.game = chessGame;
    }

    public ChessGame getChessGame() {
        return game;
    }
}
