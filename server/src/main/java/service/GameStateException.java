package service;

public class GameStateException extends Exception {
    private final String errorMessage;

    public GameStateException(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    @Override
    public String toString() {
        return "Invalid game state: " + errorMessage;
    }
}
