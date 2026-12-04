package ui;

import chess.ChessBoard;
import chess.ChessGame;
import chess.ChessPiece;
import chess.ChessPosition;
import model.GameData;

import java.util.List;
import java.util.Scanner;

public class ConsoleBoardRenderer implements BoardRenderer {
    // these colors are for a black and white board
    private static final String BORDER_BG_COLOR = EscapeSequences.SET_BG_COLOR + "238m";
    private static final String BORDER_FG_COLOR = EscapeSequences.SET_TEXT_COLOR + "22m";
    private static final String GAME_TURN_COLOR = EscapeSequences.SET_TEXT_COLOR + "12m";
    private static final String LIGHT_SQ_COLOR = EscapeSequences.SET_BG_COLOR_WHITE;
    private static final String DARK_SQ_COLOR = EscapeSequences.SET_BG_COLOR_BLACK;
    private static final String SELECTED_SQ_COLOR = EscapeSequences.SET_BG_COLOR + "213m";
    private static final String LIGHT_HIGHLIGHT_COLOR = EscapeSequences.SET_BG_COLOR + "220m";
    private static final String DARK_HIGHLIGHT_COLOR = EscapeSequences.SET_BG_COLOR + "217m";
    private static final String WHITE_PIECE_COLOR = EscapeSequences.SET_TEXT_COLOR_RED;
    private static final String BLACK_PIECE_COLOR = EscapeSequences.SET_TEXT_COLOR + "4m";
    private static final String LABEL_COLOR = EscapeSequences.SET_TEXT_COLOR_GREEN;
    private static final String PLAYER_NAME_COLOR = EscapeSequences.SET_TEXT_COLOR_WHITE;
    // these colors are for a green and beige board
//    private static final String BORDER_BG_COLOR = EscapeSequences.SET_BG_COLOR_DARK_GREEN;
//    private static final String BORDER_FG_COLOR = EscapeSequences.SET_TEXT_COLOR + "22m";
//    private static final String LIGHT_SQ_COLOR = EscapeSequences.SET_BG_COLOR + "187m";
//    private static final String DARK_SQ_COLOR = EscapeSequences.SET_BG_COLOR + "65m";
//    private static final String SELECTED_SQ_COLOR = EscapeSequences.SET_BG_COLOR + "33m";
//    private static final String LIGHT_HIGHLIGHT_COLOR = EscapeSequences.SET_BG_COLOR + "220m"; // light green
//    private static final String DARK_HIGHLIGHT_COLOR = EscapeSequences.SET_BG_COLOR + "136m";  // dark teal-green
//    private static final String LABEL_COLOR = EscapeSequences.SET_TEXT_COLOR_RED;
//    private static final String PLAYER_NAME_COLOR = EscapeSequences.SET_TEXT_COLOR_WHITE;

    @Override
    public void renderChessBoard(GameData chessGame, ChessGame.TeamColor perspective, int gameId,
                                 ChessPosition highlightPiece, List<ChessPosition> highlightPositions) {
        System.out.print(produceCompleteRendering(chessGame, perspective, gameId, highlightPiece, highlightPositions));
    }

    // package access in case we want to test the string generated
    String produceCompleteRendering(GameData chessGame, ChessGame.TeamColor perspective, int gameId,
                                    ChessPosition highlightPiece, List<ChessPosition> highlightPositions) {
        StringBuilder rendering = new StringBuilder();
        String whitePlayerName = formatPlayerName(ChessGame.TeamColor.WHITE, chessGame.whiteUsername());
        String blackPlayerName = formatPlayerName(ChessGame.TeamColor.BLACK, chessGame.blackUsername());

        char[] files;
        char[] ranks;
        if (perspective == ChessGame.TeamColor.WHITE) {
            files = "abcdefgh".toCharArray();
            ranks = "87654321".toCharArray();
        }
        else {
            files = "hgfedcba".toCharArray();
            ranks = "12345678".toCharArray();
        }
        String turn = chessGame.game().getWhoseMove() == null ? "" :
                             "\tTurn: " + chessGame.game().getWhoseMove();
        // clear the board, move the cursor to the top, and produce the game ID
        rendering.append('\n')
//                .append(EscapeSequences.ERASE_SCREEN)
//                .append(EscapeSequences.moveCursorToLocation(1, 1))
                .append(EscapeSequences.SET_BG_COLOR_BLACK)
                .append("   ")
                .append(GAME_TURN_COLOR)
                .append("Game: ")
                .append(gameId)
                .append(turn)
                .append(EscapeSequences.RESET_BG_COLOR)
                .append(EscapeSequences.RESET_TEXT_COLOR)
                .append('\n');

        rendering.append(drawPlayerName(perspective == ChessGame.TeamColor.WHITE ? blackPlayerName : whitePlayerName));
        rendering.append(drawFiles(files));
        rendering.append(drawBoardWithRanks(chessGame.game().getBoard(), ranks, files,
                                            highlightPiece, highlightPositions));
        rendering.append(drawFiles(files));
        rendering.append(drawPlayerName(perspective == ChessGame.TeamColor.WHITE ? whitePlayerName : blackPlayerName));
        // clean the rest of the terminal and prepare it for user interaction
        rendering.append(EscapeSequences.RESET_BG_COLOR)
                .append(EscapeSequences.RESET_TEXT_COLOR)
                .append('\n');
        return rendering.toString();
    }

    private String formatPlayerName(ChessGame.TeamColor color, String username) {
        return String.format("%15s: %-13s", color.name() + " Player",username);
    }

    private String getSquareBackground(int row, int col, ChessPosition pos,
                                       ChessPosition highlightSq, List<ChessPosition> highlightPossibilities) {
        if (pos.equals(highlightSq)) {
            return SELECTED_SQ_COLOR;
        }
        int evenOdd = (row + col) % 2;
        if (highlightPossibilities.contains(pos)) {
            return evenOdd == 0 ? LIGHT_HIGHLIGHT_COLOR : DARK_HIGHLIGHT_COLOR;
        }
        else {
            return evenOdd == 0 ? LIGHT_SQ_COLOR : DARK_SQ_COLOR;
        }
    }

    private String drawBoardWithRanks(ChessBoard chessBoard, char[] ranks, char[] files,
                                      ChessPosition highlightPiece, List<ChessPosition> highlightPositions) {
        StringBuilder board = new StringBuilder();
        int renderRow = 1;
        for (char rank : ranks) {
            drawRankColumn(board, rank);
            int r = Character.digit(rank, 10);
            for (int c = 1; c <= ChessBoard.getBoardSize(); c++) {
                ChessPosition position = new ChessPosition(r, files[c-1] - 'a' + 1);
                String bgColor = getSquareBackground(renderRow, c, position, highlightPiece, highlightPositions);
                ChessPiece piece = chessBoard.getPiece(position);
                String renderedPiece = mapPieceToRendered(piece);
                board.append(bgColor).append(renderedPiece);
            }
            drawRankColumn(board, rank);
            board.append(EscapeSequences.RESET_BG_COLOR).append(EscapeSequences.RESET_TEXT_COLOR).append('\n');
            renderRow++;
        }
        return board.toString();
    }

    private void drawRankColumn(StringBuilder builder, char rank) {
        builder.append(BORDER_BG_COLOR)
                .append(BORDER_FG_COLOR).append(' ')
                .append(LABEL_COLOR).append(rank)
                .append(BORDER_FG_COLOR).append(' ');
    }

    private String drawPlayerName(String playerName) {
        return String.format("%s%s%s%s%s\n", BORDER_BG_COLOR, PLAYER_NAME_COLOR, playerName,
                EscapeSequences.RESET_BG_COLOR, EscapeSequences.RESET_TEXT_COLOR);
    }

    private String drawFiles(char[] files) {
        StringBuilder filesRow = new StringBuilder();
        filesRow.append(BORDER_BG_COLOR).append(BORDER_FG_COLOR).append(EscapeSequences.EMPTY);
        for (char file : files) {
            filesRow.append(BORDER_FG_COLOR).append(' ')
                    .append(LABEL_COLOR).append(file)
                    .append(BORDER_FG_COLOR).append(' ');
        }
        filesRow.append(BORDER_BG_COLOR).append(BORDER_FG_COLOR).append(EscapeSequences.EMPTY)
                .append(EscapeSequences.RESET_BG_COLOR).append(EscapeSequences.RESET_TEXT_COLOR).append("\n");
        return filesRow.toString();
    }

    private String mapPieceToRendered(ChessPiece piece) {
        if (piece == null) {
            return EscapeSequences.EMPTY;
        }
        String fgColor = piece.getTeamColor() == ChessGame.TeamColor.WHITE ? WHITE_PIECE_COLOR : BLACK_PIECE_COLOR;
        return fgColor + switch (piece.getPieceType()) {
            case ChessPiece.PieceType.KING -> EscapeSequences.BLACK_KING;
            case ChessPiece.PieceType.QUEEN -> EscapeSequences.BLACK_QUEEN;
            case ChessPiece.PieceType.ROOK -> EscapeSequences.BLACK_ROOK;
            case ChessPiece.PieceType.BISHOP -> EscapeSequences.BLACK_BISHOP;
            case ChessPiece.PieceType.KNIGHT -> EscapeSequences.BLACK_KNIGHT;
            case ChessPiece.PieceType.PAWN -> EscapeSequences.BLACK_PAWN;
        };
    }

    public static void main(String[] args) {
        ConsoleBoardRenderer renderer = new ConsoleBoardRenderer();
        GameData game = new GameData(999, "Betty White", "Jack Black",
                                    "The GAME", new ChessGame());
        renderer.renderChessBoard(game, ChessGame.TeamColor.WHITE, 999, null,
                List.of(new ChessPosition(1, 1), new ChessPosition(1,2),
                        new ChessPosition(1, 3), new ChessPosition(1,4),
                        new ChessPosition(1, 5), new ChessPosition(1,6),
                        new ChessPosition(1, 7), new ChessPosition(1,8),
                        new ChessPosition(8, 1), new ChessPosition(8,2),
                        new ChessPosition(8, 3), new ChessPosition(8,4),
                        new ChessPosition(8, 5), new ChessPosition(8,6),
                        new ChessPosition(8, 7), new ChessPosition(8,8)));

        System.out.print("Press enter to see the board from Black's perspective: ");
        new Scanner(System.in).nextLine();
        renderer.renderChessBoard(game, ChessGame.TeamColor.BLACK, 1000,
                new ChessPosition(7, 2),
                List.of(new ChessPosition(3, 3),
                        new ChessPosition(4, 4),
                        new ChessPosition(5, 5),
                        new ChessPosition(6, 6),
                        new ChessPosition(3, 6),
                        new ChessPosition(4, 5),
                        new ChessPosition(5, 4),
                        new ChessPosition(6, 3)));
    }
}
