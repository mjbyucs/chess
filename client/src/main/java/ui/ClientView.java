package ui;

import chess.ChessGame;
import chess.ChessPosition;
import controller.MenuItem;
import model.GameData;
import model.GameList;
import model.UserStatus;

import java.util.List;

public interface ClientView {
    void displayWelcomeMessage();
    String getUserRequest();
    void setCurrentUserStatus(UserStatus status);
    void displayPrompt(UserStatus status);
    void displayMenu(List<MenuItem> menuItems);
    void displayMessage(String message);
    void displayErrorMessage(String message);
    void displayChessBoard(GameData gameData, ChessGame.TeamColor perspective, int gameId);
    void displayChessBoard(GameData gameData, ChessGame.TeamColor perspective, int gameId,
                           ChessPosition optionPosition);
    void displayGameList(GameList games);
    int mapInternalGameIdToViewId(int gameId);
    int mapViewGameIdToInternalId(int gameId);
}
