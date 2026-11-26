package ui;

import chess.ChessGame;
import controller.MenuItem;
import model.GameData;
import model.GameList;

import java.util.List;

public interface ClientView {
    void displayWelcomeMessage();
    String getUserRequest();
    void displayPrompt(String status);
    void displayMenu(List<MenuItem> menuItems);
    void displayMessage(String message);
    void displayErrorMessage(String message);
    void displayChessBoard(GameData gameData, ChessGame.TeamColor perspective, int gameId);
    void displayGameList(GameList games);
    int mapInternalGameIdToViewId(int gameId);
    int mapViewGameIdToInternalId(int gameId);
}
