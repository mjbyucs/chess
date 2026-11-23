package websocket.messages;

public class ErrorMessage extends ServerMessage {
    private final String errorMessage;

    public ErrorMessage(String errorMessage) {
        super(ServerMessageType.ERROR);
        this.errorMessage = "ERROR: " + errorMessage;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}

