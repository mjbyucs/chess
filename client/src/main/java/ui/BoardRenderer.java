package ui;

import chess.ChessGame;
import chess.ChessPosition;
import model.GameData;

import java.util.List;

public interface BoardRenderer {
    void renderChessBoard(GameData chessGame, ChessGame.TeamColor perspective, int gameId,
                          ChessPosition highlightPiece, List<ChessPosition> highlightPositions);
}
