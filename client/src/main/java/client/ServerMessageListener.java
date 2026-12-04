package client;

import websocket.messages.ServerMessage;

public interface ServerMessageListener {
    void onMessage(ServerMessage message);
    void onClose();
    void onError(Throwable thr);
}
