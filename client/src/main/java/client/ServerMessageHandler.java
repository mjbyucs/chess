package client;

import ui.ClientView;
import websocket.messages.ErrorMessage;
import websocket.messages.GameUpdateMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

public class ServerMessageHandler implements ServerMessageListener {
    private final SessionService sessionService;
    private final ClientView clientView;

    public ServerMessageHandler(SessionService sessionService, ClientView clientView) {
        this.sessionService = sessionService;
        this.clientView = clientView;
    }

    @Override
    public void onMessage(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                GameUpdateMessage update = (GameUpdateMessage) message;
                sessionService.updateGameData(update.getGameData());
                if (update.getGameData().game().isGameOver()) {
                    sessionService.setGameOver();
                }
                System.out.println("Display the board [" + sessionService.getGameData().gameID() + "] " +
                        " perspective: " + sessionService.getPerspective() +
                        " local ID: " + sessionService.getLocalGameNumber());
                clientView.displayChessBoard(sessionService.getGameData(), sessionService.getPerspective(),
                                            sessionService.getLocalGameNumber());
                clientView.displayPrompt(sessionService.getUserStatus());
            }
            case NOTIFICATION -> {
                NotificationMessage notification = (NotificationMessage) message;
                clientView.displayMessage(notification.getMessage());
            }
            case ERROR -> {
                ErrorMessage error = (ErrorMessage) message;
                clientView.displayErrorMessage(error.getErrorMessage());
            }
        }
    }
}