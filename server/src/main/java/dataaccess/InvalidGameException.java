package dataaccess;

public class InvalidGameException extends Exception {
    private final int gameID;

    public InvalidGameException(int gameID) {
        this.gameID = gameID;
    }

    public int getGameID() {
        return gameID;
    }

    @Override
    public String toString() {
        return "Invalid game ID " + gameID;
    }
}
