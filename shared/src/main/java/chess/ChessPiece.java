package chess;

import java.util.Collection;
import java.util.Objects;

/**
 * Represents a single chess piece
 * <p>
 * Note: You can add to this class, but you may not alter
 * signature of the existing methods.
 */
public class ChessPiece {
    private final PieceType type;
    private final ChessGame.TeamColor color;

    public ChessPiece(ChessGame.TeamColor pieceColor, PieceType type) {
        this.type = Objects.requireNonNull(type, "type");
        this.color = Objects.requireNonNull(pieceColor, "pieceColor");
    }

    /**
     * The various different chess piece options
     */
    public enum PieceType {
        KING,
        QUEEN,
        BISHOP,
        KNIGHT,
        ROOK,
        PAWN
    }

    /**
     * @return Which team this chess piece belongs to
     */
    public ChessGame.TeamColor getTeamColor() {
        return color;
    }

    /**
     * @return which type of chess piece this piece is
     */
    public PieceType getPieceType() {
        return type;
    }

    /**
     * Calculates all the positions a chess piece can move to
     * Does not take into account moves that are illegal due to leaving the king in
     * danger
     *
     * @return Collection of valid moves
     */
    public Collection<ChessMove> pieceMoves(ChessBoard board, ChessPosition myPosition) {
        Objects.requireNonNull(board, "board");
        Objects.requireNonNull(myPosition, "position");
        if (!this.equals(board.getPiece(myPosition))) {
            throw new IllegalArgumentException("This piece is not located at the given position");
        }

        return MoveGenerator.generateMoves(board, this, myPosition);
    }

    /**
     * Calculates all the positions a chess piece can attack another square.
     *
     * @return Collection of moves that a piece could use to attack if a piece existed at the target position
     */
    public Collection<ChessMove> pieceAttacks(ChessBoard board, ChessPosition myPosition) {
        Objects.requireNonNull(board, "board");
        Objects.requireNonNull(myPosition, "position");
        if (!this.equals(board.getPiece(myPosition))) {
            throw new IllegalArgumentException("This piece is not located at the given position");
        }

        return MoveGenerator.generateAttacks(board, this, myPosition);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ChessPiece that = (ChessPiece) o;
        return type == that.type && color == that.color;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, color);
    }

    @Override
    public String toString() {
        return color + " " + type;
    }
}
