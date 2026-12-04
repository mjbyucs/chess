package client;

import ui.ClientView;
import websocket.messages.ErrorMessage;
import websocket.messages.GameUpdateMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ServerMessageHandler implements ServerMessageListener {
    private final SessionService sessionService;
    private final ClientView clientView;
    private final Logger logger = Logger.getLogger(ServerMessageHandler.class.getName());

    public ServerMessageHandler(SessionService sessionService, ClientView clientView) {
        this.sessionService = sessionService;
        this.clientView = clientView;
        logger.setLevel(Level.WARNING);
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
                clientView.displayChessBoard(sessionService.getGameData(), sessionService.getPerspective(),
                                            sessionService.getLocalGameNumber());
                clientView.displayPrompt(sessionService.getUserStatus());
            }
            case NOTIFICATION -> {
                NotificationMessage notification = (NotificationMessage) message;
                clientView.displayMessage(notification.getMessage());
                // OK I hate this but we need to refresh the game if the message was about someone joining or leaving
                if (notification.getMessage().contains("the game as the")) {
                    try {
                        sessionService.refreshGamePlayers();
                    } catch (ResponseException e) {
                        logger.log(Level.SEVERE, "Error updating game list.", e);
                    }
                }
            }
            case ERROR -> {
                ErrorMessage error = (ErrorMessage) message;
                clientView.displayErrorMessage(error.getErrorMessage());
            }
        }
    }

    @Override
    public void onClose() {
        logger.info("Session closed. Current state: " + sessionService.getUserStatus());
    }

    @Override
    public void onError(Throwable thr) {
        logger.info("Session error. Current state: " + sessionService.getUserStatus() + "\nThrowable: " + thr);
    }
}