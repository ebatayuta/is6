package nogi.nozaki.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import nogi.nozaki.model.MoveHistory;

class ChessRuleServiceTest {

  private static final String INITIAL_BOARD =
      "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

  private final ChessRuleService chessRuleService = new ChessRuleService();

  @Test
  void whitePawnMovesTwoSquaresAndChangesTurn() {
    ChessRuleService.MoveResult result = chessRuleService.move(INITIAL_BOARD, "白", "白", 52, 36);

    assertEquals('.', result.board().charAt(52));
    assertEquals('P', result.board().charAt(36));
    assertEquals("黒", result.turn());
  }

  @Test
  void blockedBishopMoveIsRejected() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(INITIAL_BOARD, "白", "白", 58, 30));
  }

  @Test
  void wrongTurnIsRejected() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(INITIAL_BOARD, "白", "黒", 12, 28));
  }

  @Test
  void ownPieceDestinationIsRejected() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(INITIAL_BOARD, "白", "白", 52, 60));
  }

  @Test
  void pawnCapturesOpponentPiece() {
    String board = ".".repeat(64);
    board = replace(board, 36, 'P');
    board = replace(board, 27, 'p');

    ChessRuleService.MoveResult result = chessRuleService.move(board, "白", "白", 36, 27);

    assertEquals('.', result.board().charAt(36));
    assertEquals('P', result.board().charAt(27));
  }

  @Test
  void whiteCanCaptureEnPassantImmediatelyAfterBlackPawnMovesTwoSquares() {
    String board = ".".repeat(64);
    board = replace(board, 28, 'P');
    board = replace(board, 27, 'p');
    MoveHistory previousMove = new MoveHistory("match", 1, "黒", 11, 27);

    ChessRuleService.MoveResult result = chessRuleService.move(
        board, "白", "白", 28, 19, null, previousMove);

    assertEquals('.', result.board().charAt(28));
    assertEquals('P', result.board().charAt(19));
    assertEquals('.', result.board().charAt(27));
    assertEquals("黒", result.turn());
  }

  @Test
  void blackCanCaptureEnPassantImmediatelyAfterWhitePawnMovesTwoSquares() {
    String board = ".".repeat(64);
    board = replace(board, 35, 'p');
    board = replace(board, 36, 'P');
    MoveHistory previousMove = new MoveHistory("match", 1, "白", 52, 36);

    ChessRuleService.MoveResult result = chessRuleService.move(
        board, "黒", "黒", 35, 44, null, previousMove);

    assertEquals('.', result.board().charAt(35));
    assertEquals('p', result.board().charAt(44));
    assertEquals('.', result.board().charAt(36));
    assertEquals("白", result.turn());
  }

  @Test
  void enPassantIsRejectedWhenPreviousMoveWasNotADoubleStep() {
    String board = replace(replace(".".repeat(64), 28, 'P'), 27, 'p');
    MoveHistory previousMove = new MoveHistory("match", 3, "黒", 12, 20);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 28, 19, null, previousMove));
  }

  @Test
  void enPassantIsRejectedWhenPawnsAreNotAdjacent() {
    String board = replace(replace(".".repeat(64), 29, 'P'), 27, 'p');
    MoveHistory previousMove = new MoveHistory("match", 1, "黒", 11, 27);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 29, 20, null, previousMove));
  }

  @Test
  void enPassantIsRejectedWhenItWouldExposeOwnKingToCheck() {
    String board = replace(replace(replace(replace(".".repeat(64), 31, 'K'), 24, 'r'), 30, 'P'),
        29, 'p');
    MoveHistory previousMove = new MoveHistory("match", 1, "黒", 13, 29);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 30, 21, null, previousMove));
  }

  @Test
  void whiteCanCastleKingsideAndMovesKingAndRook() {
    String board = replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'), 4, 'k');

    ChessRuleService.MoveResult result = chessRuleService.move(
        board, "白", "白", 60, 62, null, null, null);

    assertEquals('.', result.board().charAt(60));
    assertEquals('K', result.board().charAt(62));
    assertEquals('.', result.board().charAt(63));
    assertEquals('R', result.board().charAt(61));
  }

  @Test
  void blackCanCastleQueensideAndMovesKingAndRook() {
    String board = replace(replace(replace(".".repeat(64), 4, 'k'), 0, 'r'), 60, 'K');

    ChessRuleService.MoveResult result = chessRuleService.move(
        board, "黒", "黒", 4, 2, null, null, null);

    assertEquals('.', result.board().charAt(4));
    assertEquals('k', result.board().charAt(2));
    assertEquals('.', result.board().charAt(0));
    assertEquals('r', result.board().charAt(3));
  }

  @Test
  void castlingIsRejectedWhenKingOrRookHasMoved() {
    String board = replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'), 4, 'k');

    MoveHistory kingMoved = new MoveHistory("match", 1, "白", 60, 52);
    MoveHistory rookMoved = new MoveHistory("match", 1, "白", 63, 55);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 60, 62, null, null,
            java.util.List.of(kingMoved)));
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 60, 62, null, null,
            java.util.List.of(rookMoved)));
  }

  @Test
  void castlingIsRejectedWhenKingIsInCheck() {
    String board = replace(replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'),
        4, 'k'), 62, 'r');

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 60, 62, null, null, null));
  }

  @Test
  void castlingIsRejectedWhenTransitOrDestinationIsAttacked() {
    String transitAttack = replace(replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'),
        4, 'k'), 13, 'r');

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(transitAttack, "白", "白", 60, 62, null, null, null));

    String destinationAttack = replace(replace(replace(replace(".".repeat(64), 60, 'K'),
        63, 'R'), 4, 'k'), 6, 'r');
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(destinationAttack, "白", "白", 60, 62, null, null, null));
  }

  @Test
  void castlingIsRejectedWhenQueensidePathIsBlocked() {
    String board = replace(replace(replace(replace(".".repeat(64), 60, 'K'), 56, 'R'),
        57, 'N'), 4, 'k');

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 60, 58, null, null, null));
  }

  @Test
  void castlingIsRejectedWhenKingOrRookHasMovedToOriginalSquare() {
    String board = replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'), 4, 'k');
    MoveHistory rookMovedBack = new MoveHistory("match", 2, "白", 55, 63);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 60, 62, null, null,
            java.util.List.of(rookMovedBack)));
  }

  @Test
  void nextMoveUsesBoardAfterCastling() {
    String board = replace(replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'),
        4, 'k'), 12, 'p');

    ChessRuleService.MoveResult castled = chessRuleService.move(
        board, "白", "白", 60, 62, null, null, null);
    ChessRuleService.MoveResult nextMove = chessRuleService.move(
        castled.board(), castled.turn(), "黒", 12, 28);

    assertEquals('.', nextMove.board().charAt(12));
    assertEquals('p', nextMove.board().charAt(28));
  }

  @Test
  void legalMovesForInitialWhitePawnIncludeOneAndTwoSquareMoves() {
    List<ChessRuleService.LegalMove> moves =
        chessRuleService.legalMoves(INITIAL_BOARD, "白", "白", 52);

    assertEquals(Set.of(36, 44), destinations(moves));
    assertTrue(moves.stream().noneMatch(ChessRuleService.LegalMove::capture));
  }

  @Test
  void legalMovesForKnightContainOnlyKnightDestinations() {
    String board = position(60, 'K', 4, 'k', 42, 'N');

    Set<Integer> destinations = destinations(chessRuleService.legalMoves(board, "白", "白", 42));

    assertEquals(Set.of(25, 27, 32, 36, 48, 52, 57, 59), destinations);
  }

  @Test
  void bishopQueenAndKingUseTheirExpectedMovementPatterns() {
    String bishopBoard = position(60, 'K', 4, 'k', 35, 'B');
    Set<Integer> bishopMoves = destinations(
        chessRuleService.legalMoves(bishopBoard, "白", "白", 35));
    assertTrue(bishopMoves.contains(26));
    assertFalse(bishopMoves.contains(34));

    String queenBoard = position(60, 'K', 4, 'k', 35, 'Q');
    Set<Integer> queenMoves = destinations(
        chessRuleService.legalMoves(queenBoard, "白", "白", 35));
    assertTrue(queenMoves.contains(34));
    assertTrue(queenMoves.contains(26));
    assertFalse(queenMoves.contains(45));

    String kingBoard = position(60, 'K', 4, 'k', 0, 'r');
    Set<Integer> kingMoves = destinations(
        chessRuleService.legalMoves(kingBoard, "白", "白", 60));
    assertEquals(Set.of(51, 52, 53, 59, 61), kingMoves);
  }

  @Test
  void slidingPieceMovesStopAtFriendlyBlockers() {
    String board = position(60, 'K', 4, 'k', 56, 'R');
    board = replace(board, 48, 'P');

    Set<Integer> destinations = destinations(chessRuleService.legalMoves(board, "白", "白", 56));

    assertFalse(destinations.contains(48));
    assertFalse(destinations.contains(40));
    assertTrue(destinations.contains(57));
  }

  @Test
  void legalMovesMarkCapturesAndExcludeMovesThatExposeOwnKingToCheck() {
    String captureBoard = position(60, 'K', 4, 'k', 40, 'R');
    captureBoard = replace(captureBoard, 32, 'p');
    List<ChessRuleService.LegalMove> captureMoves =
        chessRuleService.legalMoves(captureBoard, "白", "白", 40);
    assertTrue(captureMoves.contains(new ChessRuleService.LegalMove(32, true)));
    assertTrue(captureMoves.contains(new ChessRuleService.LegalMove(48, false)));

    String pinnedBoard = position(60, 'K', 4, 'r', 52, 'R');
    pinnedBoard = replace(pinnedBoard, 0, 'k');
    Set<Integer> pinnedMoves = destinations(
        chessRuleService.legalMoves(pinnedBoard, "白", "白", 52));
    assertFalse(pinnedMoves.contains(51));
    assertTrue(pinnedMoves.contains(44));
  }

  @Test
  void legalMovesRejectWrongTurnAndDoNotIncludePromotionOrCastling() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.legalMoves(INITIAL_BOARD, "黒", "白", 52));

    String promotionBoard = position(63, 'K', 7, 'k', 8, 'P');
    assertFalse(destinations(chessRuleService.legalMoves(promotionBoard, "白", "白", 8))
        .contains(0));

    String castlingBoard = position(60, 'K', 63, 'R', 4, 'k');
    assertFalse(destinations(chessRuleService.legalMoves(castlingBoard, "白", "白", 60))
        .contains(62));
  }

  private Set<Integer> destinations(List<ChessRuleService.LegalMove> moves) {
    return moves.stream().map(ChessRuleService.LegalMove::to).collect(Collectors.toSet());
  }

  private String position(int firstIndex, char firstPiece, int secondIndex, char secondPiece,
      int thirdIndex, char thirdPiece) {
    return replace(replace(replace(".".repeat(64), firstIndex, firstPiece), secondIndex,
        secondPiece), thirdIndex, thirdPiece);
  }

  private String replace(String board, int index, char piece) {
    StringBuilder result = new StringBuilder(board);
    result.setCharAt(index, piece);
    return result.toString();
  }
}
