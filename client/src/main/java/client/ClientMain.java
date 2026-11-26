package client;

import controller.GameController;
import model.SessionState;
import ui.ClientView;
import ui.ConsoleBoardRenderer;
import ui.ConsoleClientView;

import java.util.Scanner;

public class ClientMain {
    public static void main(String[] args) {
        System.out.println("♕ CS240 Chess Client");

        int defaultPort = 8080;
        if (args.length == 3 && "--port".equals(args[1])) {
            defaultPort = Integer.parseInt(args[2]);
        }
        ServerFacade serverFacade = new ServerFacade(defaultPort);
        SessionService sessionService = new SessionService(new SessionState(), serverFacade);
        ClientView clientView = new ConsoleClientView(new Scanner(System.in), new ConsoleBoardRenderer());
        ServerMessageHandler serverMessageHandler = new ServerMessageHandler(sessionService, clientView);
        serverFacade.registerMessageHandler(serverMessageHandler);
        GameController gameController = new GameController(clientView, sessionService);
        gameController.runGame();
    }
}
